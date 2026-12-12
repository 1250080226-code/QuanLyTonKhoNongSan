[CmdletBinding()]
param([ValidateRange(1,65535)][int]$SqlPort = 1433)

. (Join-Path $PSScriptRoot 'dev-common.ps1')
$taskEnvironmentFile = Join-Path $taskProjectRoot 'backend\.env'
if (Test-Path -LiteralPath $taskEnvironmentFile) {
    Write-Output 'backend/.env already exists; no database or credential changes made.'
    exit 0
}
$taskSqlCmd = (Get-Command sqlcmd -ErrorAction Stop).Source
$taskServer = 'tcp:127.0.0.1,' + $SqlPort
$taskDatabase = 'NongSanInventoryDev'
$taskExists = (& $taskSqlCmd -S $taskServer -E -C -b -l 5 -h -1 -W -Q "SET NOCOUNT ON; SELECT COUNT(*) FROM sys.databases WHERE name=N'$taskDatabase';") -join ''
if ($LASTEXITCODE -ne 0) { throw 'Cannot inspect local development database.' }
if ($taskExists.Trim() -eq '0') {
    & $taskSqlCmd -S $taskServer -E -C -b -l 5 -Q "CREATE DATABASE [$taskDatabase];"
    if ($LASTEXITCODE -ne 0) { throw 'Cannot create development database.' }
    & $taskSqlCmd -S $taskServer -E -C -b -l 5 -d $taskDatabase -Q "EXEC sys.sp_addextendedproperty @name=N'NongSanProject', @value=N'QuanLyTonKhoNongSan';"
    if ($LASTEXITCODE -ne 0) { throw 'Cannot mark development database ownership.' }
} else {
    $taskOwned = (& $taskSqlCmd -S $taskServer -E -C -b -l 5 -h -1 -W -d $taskDatabase -Q "SET NOCOUNT ON; SELECT COUNT(*) FROM sys.extended_properties WHERE class=0 AND name=N'NongSanProject' AND CONVERT(nvarchar(100),value)=N'QuanLyTonKhoNongSan';") -join ''
    if ($LASTEXITCODE -ne 0 -or $taskOwned.Trim() -ne '1') { throw 'Existing database is not marked for this project. Select a reviewed target manually.' }
}
$taskRandom = [Security.Cryptography.RandomNumberGenerator]::Create()
try {
    $taskKeyBytes = New-Object byte[] 32
    $taskPasswordBytes = New-Object byte[] 24
    $taskRandom.GetBytes($taskKeyBytes)
    $taskRandom.GetBytes($taskPasswordBytes)
} finally { $taskRandom.Dispose() }
$taskKey = [Convert]::ToBase64String($taskKeyBytes)
$taskPassword = 'Aa1!' + [Convert]::ToBase64String($taskPasswordBytes)
$taskEnvironment = @"
# Local development only. Generated secrets are intentionally not printed.
INVENTORY_JDBC_URL=jdbc:sqlserver://127.0.0.1:$SqlPort;databaseName=$taskDatabase;integratedSecurity=true;encrypt=true;trustServerCertificate=true
INVENTORY_JWT_SECRET_BASE64=$taskKey
INVENTORY_BOOTSTRAP_ENABLED=true
INVENTORY_ADMIN_USERNAME=admin
INVENTORY_ADMIN_PASSWORD=$taskPassword
INVENTORY_PORT=8080
"@
[IO.File]::WriteAllText($taskEnvironmentFile, $taskEnvironment, (New-Object Text.UTF8Encoding($false)))
Write-Output 'Development database prepared. Local credentials saved only in ignored backend/.env.'
