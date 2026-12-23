$ErrorActionPreference = "Stop"
$projectDir = Split-Path -Parent $MyInvocation.MyCommand.Path

& (Join-Path $projectDir "build.ps1")

function Resolve-Java {
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += Join-Path $env:JAVA_HOME "bin\java.exe" }
    $candidates += "C:\Program Files\Java\jdk-17.0.3.1\bin\java.exe"
    foreach ($c in $candidates) { if (Test-Path $c) { return $c } }
    $cmd = Get-Command java -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    throw "java.exe non trovato."
}

$java = Resolve-Java
$cp = Join-Path $projectDir "build\classes"

Push-Location $projectDir
try {
    & $java "-Dfile.encoding=UTF-8" -cp $cp it.poliba.twogood2bewasted.ValidationTestSuite
    if ($LASTEXITCODE -ne 0) {
        throw "Suite di validazione fallita (exit code $LASTEXITCODE)"
    }
} finally {
    Pop-Location
}
