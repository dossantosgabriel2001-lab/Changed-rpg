//go:build windows

package main

import (
    "fmt"
    "os"
    "os/exec"
    "path/filepath"
    "strings"
    "syscall"
    "time"
    "unsafe"
)

var (
    user32 = syscall.NewLazyDLL("user32.dll")
    messageBoxW = user32.NewProc("MessageBoxW")
)

const (
    mbOK       = 0x00000000
    mbIconError = 0x00000010
    createNoWindow = 0x08000000
)

func showError(message string) {
    title, _ := syscall.UTF16PtrFromString("RPG - Erro ao iniciar")
    body, _ := syscall.UTF16PtrFromString(message)
    messageBoxW.Call(0, uintptr(unsafe.Pointer(body)), uintptr(unsafe.Pointer(title)), mbOK|mbIconError)
}

func logLine(file *os.File, format string, args ...any) {
    if file == nil { return }
    fmt.Fprintf(file, "[%s] %s\r\n", time.Now().Format("2006-01-02 15:04:05"), fmt.Sprintf(format, args...))
    file.Sync()
}

func javaCandidates(exeDir string) []string {
    var candidates []string
    add := func(p string) {
        if p == "" { return }
        if info, err := os.Stat(p); err == nil && !info.IsDir() {
            for _, existing := range candidates {
                if strings.EqualFold(existing, p) { return }
            }
            candidates = append(candidates, p)
        }
    }

    if home := os.Getenv("JAVA_HOME"); home != "" {
        add(filepath.Join(home, "bin", "javaw.exe"))
        add(filepath.Join(home, "bin", "java.exe"))
    }
    if p, err := exec.LookPath("javaw.exe"); err == nil { add(p) }
    if p, err := exec.LookPath("java.exe"); err == nil { add(p) }
    if p, err := exec.LookPath("java"); err == nil { add(p) }

    roots := []string{
        os.Getenv("ProgramFiles"),
        os.Getenv("ProgramFiles(x86)"),
    }
    vendorDirs := []string{"Java", "Eclipse Adoptium", "Microsoft", "Zulu", "Amazon Corretto", "BellSoft"}
    for _, root := range roots {
        if root == "" { continue }
        for _, vendor := range vendorDirs {
            matches, _ := filepath.Glob(filepath.Join(root, vendor, "*", "bin", "javaw.exe"))
            for _, p := range matches { add(p) }
            matches, _ = filepath.Glob(filepath.Join(root, vendor, "*", "bin", "java.exe"))
            for _, p := range matches { add(p) }
        }
    }

    // Alguns JDKs ficam em uma pasta local ao lado do jogo.
    for _, relative := range []string{
        filepath.Join("runtime", "bin", "javaw.exe"),
        filepath.Join("runtime", "bin", "java.exe"),
        filepath.Join("jdk", "bin", "javaw.exe"),
        filepath.Join("jdk", "bin", "java.exe"),
    } {
        add(filepath.Join(exeDir, relative))
    }
    return candidates
}

func main() {
    exePath, err := os.Executable()
    if err != nil {
        showError("Não consegui identificar a pasta do RPG.\n\n" + err.Error())
        return
    }
    exeDir := filepath.Dir(exePath)
    logPath := filepath.Join(exeDir, "RPG_execução.log")
    logFile, _ := os.Create(logPath)
    if logFile != nil { defer logFile.Close() }

    jarPath := filepath.Join(exeDir, "RPG.jar")
    logLine(logFile, "Inicializando RPG")
    logLine(logFile, "Executável: %s", exePath)
    logLine(logFile, "JAR selecionado: %s", jarPath)

    if info, statErr := os.Stat(jarPath); statErr != nil || info.IsDir() {
        msg := "Não encontrei RPG.jar na mesma pasta do RPG.exe.\n\nColoque RPG.jar ao lado deste executável."
        logLine(logFile, "ERRO: %s", msg)
        showError(msg)
        return
    }

    candidates := javaCandidates(exeDir)
    if len(candidates) == 0 {
        msg := "Não encontrei Java.\n\nInstale Java 21 ou superior e tente novamente. O comando javac não é necessário."
        logLine(logFile, "ERRO: %s", msg)
        showError(msg)
        return
    }
    javaPath := candidates[0]
    logLine(logFile, "Java selecionado: %s", javaPath)
    logLine(logFile, "O jogo será iniciado a partir do RPG.jar externo desta pasta.")

    cmd := exec.Command(javaPath, "-Dfile.encoding=UTF-8", "-jar", jarPath)
    cmd.Dir = exeDir
    if logFile != nil {
        cmd.Stdout = logFile
        cmd.Stderr = logFile
    }
    cmd.SysProcAttr = &syscall.SysProcAttr{HideWindow: true, CreationFlags: createNoWindow}
    if runErr := cmd.Run(); runErr != nil {
        logLine(logFile, "ERRO ao executar Java: %v", runErr)
        showError("O RPG não conseguiu iniciar corretamente.\n\nVeja o arquivo RPG_execução.log ao lado do executável para detalhes.")
        return
    }
    logLine(logFile, "RPG encerrado normalmente.")
}
