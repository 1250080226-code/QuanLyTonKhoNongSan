[CmdletBinding()]
param([switch]$Preview,[System.Management.Automation.PSCredential]$Credential)

. (Join-Path $PSScriptRoot 'dev-common.ps1')
Import-NongSanEnvironment
$taskDatabase=[regex]::Match($env:INVENTORY_JDBC_URL,'(?i)databaseName=([^;]+)').Groups[1].Value
if($taskDatabase -cne 'NongSanInventoryDev'){throw 'This sample-data script is restricted to NongSanInventoryDev.'}
$taskBase='http://127.0.0.1:8080/api/v1'
$taskSeed=Get-Content (Join-Path $taskProjectRoot 'database/sample-data/product-seasons.json') -Raw -Encoding utf8 | ConvertFrom-Json
if($taskSeed.products.Count -ne 10 -or @($taskSeed.products.code | Select-Object -Unique).Count -ne 10){throw 'Expected ten unique demo codes.'}
$taskUsername=if($Credential){$Credential.UserName}else{$env:INVENTORY_ADMIN_USERNAME}
$taskPassword=if($Credential){$Credential.GetNetworkCredential().Password}else{$env:INVENTORY_ADMIN_PASSWORD}
$taskLoginBody=[Text.Encoding]::UTF8.GetBytes((@{username=$taskUsername;password=$taskPassword} | ConvertTo-Json -Compress))
try{$taskLogin=Invoke-RestMethod ($taskBase+'/auth/login') -Method Post -ContentType 'application/json; charset=utf-8' -Body $taskLoginBody}
catch{throw 'Không đăng nhập được. Nếu đã đổi mật khẩu, dùng tài khoản hiện tại qua -Credential (Get-Credential), hoặc chỉnh lịch trực tiếp trong trang quản trị.'}
$taskHeaders=@{Authorization='Bearer '+$taskLogin.accessToken}
$taskProducts=@();$taskPage=0
do { $taskResult=Invoke-RestMethod ($taskBase+'/products?size=100&page='+$taskPage) -Headers $taskHeaders; $taskProducts+=@($taskResult.content);$taskPage++ } while($taskPage -lt $taskResult.totalPages)
$taskPlan=@()
foreach($taskSample in $taskSeed.products){
    if($taskSample.code -notmatch '^DEMO_SP00[1-9]$|^DEMO_SP010$'){throw 'Only known demo products may receive sample calendars.'}
    $taskMatches=@($taskProducts | Where-Object {$_.code -ceq $taskSample.code})
    if($taskMatches.Count -ne 1){throw ('Missing or duplicate demo product: '+$taskSample.code)}
    $taskProduct=$taskMatches[0]
    if(-not $taskProduct.PSObject.Properties['seasonMode']){throw 'Update the backend to V12 before seeding seasonal calendars.'}
    $taskChanged=$taskProduct.seasonMode -ceq 'UNSPECIFIED' -and @($taskProduct.seasonMonths).Count -eq 0 -and [string]::IsNullOrWhiteSpace($taskProduct.seasonNote)
    $taskBody=[ordered]@{code=$taskProduct.code;name=$taskProduct.name;categoryId=$taskProduct.categoryId;unitId=$taskProduct.unitId;issueStrategy=$taskProduct.issueStrategy;safetyStock=$taskProduct.safetyStock;storageNote=$taskProduct.storageNote;isActive=$taskProduct.isActive;expectedVersion=$taskProduct.version;seasonMode=$taskSample.seasonMode;seasonMonths=@($taskSample.seasonMonths);seasonNote=$taskSeed.seasonNote}
    $taskPlan+=,[pscustomobject]@{product=$taskProduct;body=$taskBody;changed=$taskChanged}
}
if($Preview){$taskPlan | ForEach-Object {[pscustomobject]@{code=$_.product.code;name=$_.product.name;willUpdate=$_.changed;mode=$_.body.seasonMode;months=$_.body.seasonMonths}} | ConvertTo-Json -Depth 4; return}
$taskEvidence=Join-Path $taskProjectRoot '.verification/seasonality-20261115'
$null=New-Item -ItemType Directory -Path $taskEvidence -Force
$taskSnapshot=Join-Path $taskEvidence ('sample-calendars-before-'+[guid]::NewGuid().ToString('N')+'.json')
$taskPlan.product | Select-Object id,code,version,seasonMode,seasonMonths,seasonNote | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $taskSnapshot -Encoding utf8
$taskUpdated=0
foreach($taskEntry in $taskPlan){
    if(-not $taskEntry.changed){continue}
    $taskBytes=[Text.Encoding]::UTF8.GetBytes(($taskEntry.body | ConvertTo-Json -Depth 4 -Compress))
    $taskSaved=Invoke-RestMethod ($taskBase+'/products/'+$taskEntry.product.id) -Headers $taskHeaders -Method Patch -ContentType 'application/json; charset=utf-8' -Body $taskBytes
    if($taskSaved.seasonMode -cne $taskEntry.body.seasonMode){throw 'Calendar save verification failed.'}
    $taskUpdated++
}
$taskSummary=@{updated=$taskUpdated;preserved=10-$taskUpdated;snapshot=$taskSnapshot;sampleOnly=$true;verifiedUtc=[DateTime]::UtcNow.ToString('o')}
$taskSummary | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $taskEvidence 'seed-result.json') -Encoding utf8
$taskSummary | ConvertTo-Json
