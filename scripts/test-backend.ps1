[CmdletBinding()]
param([ValidateRange(1,65535)][int]$SqlPort = 1433,
      [ValidatePattern('^[A-Za-z0-9_#,*]+$')][string]$IntegrationTest = '*IT')

. (Join-Path $PSScriptRoot 'dev-common.ps1')
$null = Set-NongSanToolchain
$taskSqlCmd = (Get-Command sqlcmd -ErrorAction Stop).Source
$taskServer = 'tcp:127.0.0.1,' + $SqlPort
$taskRunId = [guid]::NewGuid().ToString('N')
$taskDatabase = 'NongSanInventory_Test_' + $taskRunId
if ($taskDatabase -notmatch '^NongSanInventory_Test_[a-f0-9]{32}$') { throw 'Invalid test database name.' }
$taskCreated = $false
$taskExitCode = 1

try {
    & $taskSqlCmd -S $taskServer -E -C -b -l 5 -Q "CREATE DATABASE [$taskDatabase];"
    if ($LASTEXITCODE -ne 0) { throw 'Cannot create isolated SQL Server test database.' }
    $taskCreated = $true
    & $taskSqlCmd -S $taskServer -E -C -b -l 5 -d $taskDatabase -Q "EXEC sys.sp_addextendedproperty @name=N'NongSanTestRun', @value=N'$taskRunId';"
    if ($LASTEXITCODE -ne 0) { throw 'Cannot mark test database ownership.' }
    $env:INVENTORY_TEST_JDBC_URL = "jdbc:sqlserver://127.0.0.1:$SqlPort;databaseName=$taskDatabase;integratedSecurity=true;encrypt=true;trustServerCertificate=true;"
    $env:INVENTORY_JDBC_URL = $env:INVENTORY_TEST_JDBC_URL
    $env:INVENTORY_BOOTSTRAP_ENABLED = 'false'
    $taskJwtSecretBytes = New-Object byte[] 32
    $taskRandomNumberGenerator = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $taskRandomNumberGenerator.GetBytes($taskJwtSecretBytes) }
    finally { $taskRandomNumberGenerator.Dispose() }
    $env:INVENTORY_JWT_SECRET_BASE64 = [Convert]::ToBase64String($taskJwtSecretBytes)
    Write-Output ('TEST_DATABASE=' + $taskDatabase)
    Push-Location (Join-Path $taskProjectRoot 'backend')
    try {
        & '.\mvnw.cmd' '-B' '-ntp' ('-Dmaven.repo.local=' + (Join-Path $taskProjectRoot '.tools\maven-repository')) '-Dinventory.build.name=nongsan-inventory-verification' ('-Dit.test=' + $IntegrationTest) '-Psqlserver-test' 'verify'
        $taskExitCode = $LASTEXITCODE
    } finally { Pop-Location }
} finally {
    if ($taskCreated) {
        # Cleanup is restricted to this exact generated name AND the ownership
        # marker read from the database created by this script, never a dev DB.
        $taskCleanup = @"
DECLARE @owned bit = 0;
SELECT @owned=1 FROM [$taskDatabase].sys.extended_properties
WHERE class=0 AND name=N'NongSanTestRun' AND CONVERT(nvarchar(32),value)=N'$taskRunId';
IF @owned <> 1 THROW 51020, 'Refusing cleanup: test ownership mismatch.', 1;
ALTER DATABASE [$taskDatabase] SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
DROP DATABASE [$taskDatabase];
"@
        & $taskSqlCmd -S $taskServer -E -C -b -l 5 -d master -Q $taskCleanup
        if ($LASTEXITCODE -ne 0) { throw ('Test database cleanup failed: ' + $taskDatabase) }
        Write-Output 'Isolated test database removed.'
    }
}
exit $taskExitCode
