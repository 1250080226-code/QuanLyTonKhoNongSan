$ErrorActionPreference = 'Stop'
$taskProjectRoot = Split-Path -Parent $PSScriptRoot
$taskFrontend = Join-Path $taskProjectRoot 'frontend'
$taskVite = Join-Path $taskFrontend 'node_modules\vite\bin\vite.js'
if (-not (Test-Path -LiteralPath $taskVite)) { throw 'Install frontend dependencies with the pinned npm version first. See frontend/README.md.' }
Push-Location $taskFrontend
try { & node $taskVite '--host' '127.0.0.1' '--port' '5173' '--strictPort'; exit $LASTEXITCODE }
finally { Pop-Location }
