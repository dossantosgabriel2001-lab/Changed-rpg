@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"

title Diagnostico de Audio - RPG

echo ============================================
echo       DIAGNOSTICO DE AUDIO DO RPG
echo ============================================
echo.
echo Pasta do projeto: %CD%
echo.

if not exist "src\AudioManager.java" (
    echo ERRO: nao encontrei src\AudioManager.java.
    echo Coloque este arquivo BAT na pasta principal do projeto,
    echo ao lado das pastas src e assets.
    pause
    exit /b 1
)

if not exist "assets\audio\normal.wav" (
    echo ERRO: nao encontrei assets\audio\normal.wav.
    echo Confira se a pasta assets\audio esta na raiz do projeto.
    pause
    exit /b 1
)

if not exist "bin" mkdir "bin"

echo [1/2] Compilando o AudioManager...
javac -encoding UTF-8 -d bin src\AudioManager.java
if errorlevel 1 (
    echo.
    echo ERRO: a compilacao do AudioManager falhou.
    pause
    exit /b 1
)

echo.
echo [2/2] Testando as quatro faixas.
echo Cada faixa sera testada por aproximadamente 6 segundos.
echo Anote ou tire uma captura de TODA a saida abaixo.
echo.

java -cp bin AudioManager all

echo.
echo ============================================
echo FIM DO TESTE
echo Envie uma captura desta janela, principalmente:
echo - Dispositivos de audio encontrados
echo - FAIXA OK / FAIXA AUSENTE
echo - Linhas [RPG AUDIO] ERRO
echo ============================================
pause
