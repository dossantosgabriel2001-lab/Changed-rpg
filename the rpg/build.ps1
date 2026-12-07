$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$buildDirectory = Join-Path $env:TEMP ("changed-rpg-build-" + [guid]::NewGuid().ToString('N'))
$jarPath = Join-Path $projectRoot 'RPG.jar'
$sourceDirectory = Join-Path $projectRoot 'src'

$javac = (Get-Command javac.exe -ErrorAction SilentlyContinue).Source
if (-not $javac -and $env:JAVA_HOME) {
    $candidate = Join-Path $env:JAVA_HOME 'bin\javac.exe'
    if (Test-Path -LiteralPath $candidate -PathType Leaf) { $javac = $candidate }
}
if (-not $javac) {
    foreach ($root in @($env:ProgramFiles, ${env:ProgramFiles(x86)})) {
        if (-not $root) { continue }
        foreach ($vendor in @('Java', 'Eclipse Adoptium', 'Microsoft', 'Zulu', 'Amazon Corretto', 'BellSoft')) {
            $candidate = Get-ChildItem -Path (Join-Path $root "$vendor\*\bin\javac.exe") `
                -File -ErrorAction SilentlyContinue | Select-Object -First 1
            if ($candidate) {
                $javac = $candidate.FullName
                break
            }
        }
        if ($javac) { break }
    }
}
if (-not $javac) {
    throw 'javac.exe não encontrado. Instale um JDK ou configure JAVA_HOME.'
}
$jarTool = Join-Path (Split-Path -Parent $javac) 'jar.exe'
if (-not (Test-Path -LiteralPath $jarTool -PathType Leaf)) {
    throw "jar.exe não encontrado ao lado de javac.exe: $jarTool"
}

if (-not (Test-Path -LiteralPath $jarPath -PathType Leaf)) {
    throw "RPG.jar não encontrado: $jarPath"
}

$sources = Get-ChildItem -LiteralPath $sourceDirectory -Filter '*.java' -File |
    ForEach-Object { $_.FullName }
if ($sources.Count -eq 0) {
    throw "Nenhum arquivo Java encontrado em $sourceDirectory"
}

New-Item -ItemType Directory -Path $buildDirectory | Out-Null
try {
    & $javac -encoding UTF-8 -d $buildDirectory $sources
    if ($LASTEXITCODE -ne 0) {
        throw "javac terminou com código $LASTEXITCODE"
    }

    & $jarTool uf $jarPath -C $buildDirectory .
    if ($LASTEXITCODE -ne 0) {
        throw "jar terminou com código $LASTEXITCODE"
    }
}
finally {
    Remove-Item -LiteralPath $buildDirectory -Recurse -Force -ErrorAction SilentlyContinue
}