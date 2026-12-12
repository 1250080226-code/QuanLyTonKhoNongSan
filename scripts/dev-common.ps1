$ErrorActionPreference = 'Stop'
$taskProjectRoot = Split-Path -Parent $PSScriptRoot

function Set-NongSanToolchain {
    $taskToolchainPath = Join-Path $taskProjectRoot '.tools\toolchain.json'
    if (Test-Path -LiteralPath $taskToolchainPath) {
        $taskToolchain = Get-Content -LiteralPath $taskToolchainPath -Raw | ConvertFrom-Json
    } elseif ($env:JAVA_HOME -and (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
        $taskToolchain = [pscustomobject]@{javaHome=$env:JAVA_HOME; jdbcAuthDirectory=(Join-Path $taskProjectRoot '.tools\sqljdbc-auth')}
    } else { throw 'Configure JAVA_HOME with JDK 25. See backend/README.md.' }
    if ($env:INVENTORY_JDBC_AUTH_DIR) { $taskToolchain.jdbcAuthDirectory = $env:INVENTORY_JDBC_AUTH_DIR }
    $env:JAVA_HOME = $taskToolchain.javaHome
    $taskJavaVersion = (& (Join-Path $env:JAVA_HOME 'bin\javac.exe') -version) -join ' '
    if ($taskJavaVersion -notmatch '^javac 25\.') { throw 'JDK 25 is required by this project.' }
    $env:MAVEN_SKIP_RC = 'true'
    $env:MAVEN_USER_HOME = Join-Path $taskProjectRoot '.tools\wrapper-cache'
    $env:JAVA_TOOL_OPTIONS = '-Djava.library.path=' + $taskToolchain.jdbcAuthDirectory
    return $taskToolchain
}

function Import-NongSanEnvironment {
    $taskEnvironmentFile = Join-Path $taskProjectRoot 'backend\.env'
    if (-not (Test-Path -LiteralPath $taskEnvironmentFile)) { throw 'Create backend/.env from backend/.env.example first.' }
    foreach ($taskLine in Get-Content -LiteralPath $taskEnvironmentFile -Encoding utf8) {
        if ([string]::IsNullOrWhiteSpace($taskLine) -or $taskLine.TrimStart().StartsWith('#')) { continue }
        $taskPair = $taskLine -split '=', 2
        if ($taskPair.Count -ne 2 -or $taskPair[0] -notmatch '^INVENTORY_[A-Z0-9_]+$') {
            throw 'Invalid environment entry. Values are never executed as PowerShell.'
        }
        [Environment]::SetEnvironmentVariable($taskPair[0], $taskPair[1], 'Process')
    }
}
