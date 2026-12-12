[CmdletBinding()]
param([switch]$BackendOnly, [switch]$FrontendOnly)

$ErrorActionPreference = 'Stop'
if ($BackendOnly -and $FrontendOnly) { throw 'Choose at most one component switch.' }
$taskRoot = Split-Path -Parent $PSScriptRoot
$taskRecordPath = Join-Path $taskRoot '.verification\dev-processes.json'
if (-not (Test-Path -LiteralPath $taskRecordPath)) { Write-Output 'No recorded background processes.'; exit 0 }
$taskRecord = Get-Content -LiteralPath $taskRecordPath -Raw | ConvertFrom-Json
if ($taskRecord.workspace -ne $taskRoot) { throw 'Process record belongs to a different workspace.' }
$taskDefinitions = @()
if (-not $FrontendOnly) { $taskDefinitions += [pscustomobject]@{pid=$taskRecord.backendLauncherPid;exe='java.exe';needle=(Join-Path $taskRoot 'backend\target\nongsan-inventory-0.1.0-SNAPSHOT.jar')} }
if (-not $BackendOnly) { $taskDefinitions += [pscustomobject]@{pid=$taskRecord.frontendLauncherPid;exe='node.exe';needle=(Join-Path $taskRoot 'frontend\node_modules\vite\bin\vite.js')} }
foreach ($taskDefinition in $taskDefinitions) {
    # A PID from a file is not enough: verify parentage and the exact project
    # artifact in the process command line before stopping anything.
    $taskChildren = @(Get-CimInstance Win32_Process -Filter ('ParentProcessId=' + $taskDefinition.pid) | Where-Object { $_.Name -eq $taskDefinition.exe -and $_.CommandLine -and $_.CommandLine.Contains($taskDefinition.needle) })
    foreach ($taskChild in $taskChildren) {
        $taskWorkers = @(Get-CimInstance Win32_Process -Filter ('ParentProcessId=' + $taskChild.ProcessId) | Where-Object { $_.Name -eq 'esbuild.exe' -and $_.ExecutablePath -and $_.ExecutablePath.StartsWith((Join-Path $taskRoot 'frontend\node_modules'),[StringComparison]::OrdinalIgnoreCase) })
        Stop-Process -Id $taskChild.ProcessId -Force
        foreach ($taskWorker in $taskWorkers) { Stop-Process -Id $taskWorker.ProcessId -Force -ErrorAction SilentlyContinue }
        Write-Output ('Stopped project process ' + $taskChild.ProcessId)
    }
    $taskLauncher = Get-Process -Id $taskDefinition.pid -ErrorAction SilentlyContinue
    if ($taskChildren.Count -gt 0 -and $taskLauncher) { $null = $taskLauncher.WaitForExit(3000) }
}
