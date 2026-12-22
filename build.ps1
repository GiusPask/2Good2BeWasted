$ErrorActionPreference = "Stop"
$projectDir = Split-Path -Parent $MyInvocation.MyCommand.Path

function Resolve-JdkBin {
    param([string]$ToolName)
    $candidates = @()
    if ($env:JAVA_HOME) {
        $candidates += Join-Path $env:JAVA_HOME "bin\$ToolName.exe"
    }
    $candidates += "C:\Program Files\Java\jdk-17.0.3.1\bin\$ToolName.exe"
    foreach ($c in $candidates) {
        if (Test-Path $c) { return $c }
    }
    $cmd = Get-Command $ToolName -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    throw "JDK 17 ($ToolName) non trovato. Configurare JAVA_HOME."
}

$javac = Resolve-JdkBin -ToolName "javac"
$outDir = Join-Path $projectDir "build\classes"
if (Test-Path $outDir) { Remove-Item -Recurse -Force $outDir }
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

$sources = Get-ChildItem -Path (Join-Path $projectDir "src") -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
if ($sources.Count -eq 0) {
    throw "Nessun file sorgente .java trovato in $projectDir\src"
}

Write-Host "Compilazione di $($sources.Count) file Java con $javac ..."
& $javac -encoding UTF-8 -d $outDir $sources
if ($LASTEXITCODE -ne 0) {
    throw "Compilazione fallita (exit code $LASTEXITCODE)"
}
Write-Host "Compilazione completata con successo -> $outDir" -ForegroundColor Green
