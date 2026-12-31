param([int]$Port = 8080)
$ErrorActionPreference = "Stop"
$projectDir = Split-Path -Parent $MyInvocation.MyCommand.Path

& (Join-Path $projectDir "build.ps1")

$existingPids = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue |
    Select-Object -ExpandProperty OwningProcess -Unique
if ($existingPids) {
    foreach ($procId in $existingPids) {
        Write-Host "Porta $Port gia' occupata (PID $procId): arresto istanza precedente..."
        Stop-Process -Id $procId -Force -ErrorAction SilentlyContinue
    }
    Start-Sleep -Milliseconds 300
}

$java = "C:\Program Files\Java\jdk-17.0.3.1\bin\java.exe"
if (-not (Test-Path $java)) {
    if ($env:JAVA_HOME) { $java = Join-Path $env:JAVA_HOME "bin\java.exe" }
    else { $java = "java" }
}
$cp = Join-Path $projectDir "build\classes"

Push-Location $projectDir
try {
    & $java "-Dfile.encoding=UTF-8" -cp $cp it.poliba.twogood2bewasted.Main $Port
} finally {
    Pop-Location
}
