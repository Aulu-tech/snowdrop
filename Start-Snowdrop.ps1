param([switch]$Check)
$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    $snowdropTools = Join-Path (Split-Path $PSScriptRoot -Parent) '.kawaii-tools'
    $snowdropJdk = Get-ChildItem (Join-Path $snowdropTools 'jdk') -Directory | Where-Object { Test-Path (Join-Path $_.FullName 'bin/javac.exe') } | Select-Object -First 1
    if ($snowdropJdk) { $env:JAVA_HOME = $snowdropJdk.FullName; $env:GRADLE_USER_HOME = Join-Path $snowdropTools 'gradle-cache' }
    $env:DEBUG = ''
    $snowdropArgs = @('--no-daemon','--console=plain')
    if ($Check) { $snowdropArgs += @('test','jar') } else { $snowdropArgs += 'run' }
    & .\gradlew.bat @snowdropArgs
    if ($LASTEXITCODE -ne 0) { throw "Snowdrop exited with code $LASTEXITCODE" }
} finally { Pop-Location }
