[CmdletBinding()]
param([switch]$Build)

. (Join-Path $PSScriptRoot 'dev-common.ps1')
Import-NongSanEnvironment
$null = Set-NongSanToolchain
$taskBackend = Join-Path $taskProjectRoot 'backend'
$taskJar = Join-Path $taskBackend 'target\nongsan-inventory-0.1.0-SNAPSHOT.jar'
Push-Location $taskBackend
try {
    if ($Build -or -not (Test-Path -LiteralPath $taskJar)) {
        & '.\mvnw.cmd' '-B' '-ntp' ('-Dmaven.repo.local=' + (Join-Path $taskProjectRoot '.tools\maven-repository')) '-DskipTests' 'package'
        if ($LASTEXITCODE -ne 0) { throw 'Backend build failed.' }
    }
    & (Join-Path $env:JAVA_HOME 'bin\java.exe') '-jar' $taskJar
    exit $LASTEXITCODE
} finally { Pop-Location }
