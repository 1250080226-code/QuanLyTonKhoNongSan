[CmdletBinding()]
param([switch]$Preview)

. (Join-Path $PSScriptRoot 'dev-common.ps1')
Import-NongSanEnvironment
$taskDatabase=[regex]::Match($env:INVENTORY_JDBC_URL,'(?i)databaseName=([^;]+)').Groups[1].Value
if($taskDatabase -cne 'NongSanInventoryDev'){throw 'This sample-data script is restricted to NongSanInventoryDev.'}
$taskBase='http://127.0.0.1:8080/api/v1'
$taskSeed=Get-Content (Join-Path $taskProjectRoot 'database/sample-data/public-catalog.json') -Raw -Encoding utf8 | ConvertFrom-Json
if($taskSeed.products.Count -ne 10 -or @($taskSeed.products.code | Select-Object -Unique).Count -ne 10){throw 'Expected exactly 10 unique sample product codes.'}
$taskLoginBody=[Text.Encoding]::UTF8.GetBytes((@{username=$env:INVENTORY_ADMIN_USERNAME;password=$env:INVENTORY_ADMIN_PASSWORD} | ConvertTo-Json -Compress))
$taskLogin=Invoke-RestMethod ($taskBase+'/auth/login') -Method Post -ContentType 'application/json; charset=utf-8' -Body $taskLoginBody
$taskHeaders=@{Authorization='Bearer '+$taskLogin.accessToken}
$taskProducts=@();$taskPage=0
do {
    $taskResult=Invoke-RestMethod ($taskBase+'/products?size=100&page='+$taskPage) -Headers $taskHeaders
    $taskProducts+=@($taskResult.content);$taskPage++
} while($taskPage -lt $taskResult.totalPages)
$taskPlan=@()
foreach($taskSample in $taskSeed.products){
    if($taskSample.code -notmatch '^DEMO_SP00[1-9]$|^DEMO_SP010$'){throw 'Only the known DEMO sample codes may be published.'}
    $taskMatches=@($taskProducts | Where-Object {$_.code -ceq $taskSample.code})
    if($taskMatches.Count -ne 1 -or -not $taskMatches[0].isActive){throw ('Missing or inactive sample product: '+$taskSample.code)}
    $taskProduct=$taskMatches[0]
    # Retain existing catalog fields, images and temperature. Fill only missing
    # public text; an operator's later edits are preserved on subsequent runs.
    $taskBody=[ordered]@{code=$taskProduct.code;name=$taskProduct.name;categoryId=$taskProduct.categoryId;unitId=$taskProduct.unitId;issueStrategy=$taskProduct.issueStrategy;safetyStock=$taskProduct.safetyStock;storageNote=$taskProduct.storageNote;isActive=$taskProduct.isActive;expectedVersion=$taskProduct.version;isPublished=$true}
    $taskChanged=-not $taskProduct.isPublished
    foreach($taskField in 'publicDescription','packagingSpecification','qualityStandard'){
        $taskBody[$taskField]=if([string]::IsNullOrWhiteSpace($taskProduct.$taskField)){$taskChanged=$true;$taskSample.$taskField}else{$taskProduct.$taskField}
    }
    $taskPlan+=,[pscustomobject]@{product=$taskProduct;body=$taskBody;changed=$taskChanged}
}
if($Preview){
    $taskPlan | ForEach-Object {[pscustomobject]@{code=$_.product.code;name=$_.product.name;willUpdate=$_.changed}} | ConvertTo-Json
    return
}
$taskEvidence=Join-Path $taskProjectRoot '.verification/public-catalog-data-20261108'
$null=New-Item -ItemType Directory -Path $taskEvidence -Force
$taskBeforePath=Join-Path $taskEvidence ('public-fields-before-'+[guid]::NewGuid().ToString('N')+'.json')
$taskPlan.product | Select-Object id,code,version,isPublished,publicDescription,packagingSpecification,qualityStandard | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $taskBeforePath -Encoding utf8
$taskUpdated=0
foreach($taskEntry in $taskPlan){
    if(-not $taskEntry.changed){continue}
    $taskBodyBytes=[Text.Encoding]::UTF8.GetBytes(($taskEntry.body | ConvertTo-Json -Depth 4 -Compress))
    $taskSaved=Invoke-RestMethod ($taskBase+'/products/'+$taskEntry.product.id) -Headers $taskHeaders -Method Patch -ContentType 'application/json; charset=utf-8' -Body $taskBodyBytes
    if(-not $taskSaved.isPublished){throw ('Publication was not saved: '+$taskEntry.product.code)}
    $taskUpdated++
}
$taskPublic=Invoke-RestMethod ($taskBase+'/public/products?size=100')
$taskVisible=@($taskPublic.content | Where-Object {$_.code -cin $taskSeed.products.code})
if($taskVisible.Count -ne 10){throw 'Expected all 10 demo products in the anonymous public projection; check category/unit activation.'}
$taskSummary=[ordered]@{database=$taskDatabase;updated=$taskUpdated;demoProductsVisible=$taskVisible.Count;allHaveImages=(@($taskVisible | Where-Object {-not $_.hasImage}).Count -eq 0);snapshot=$taskBeforePath;verifiedUtc=[DateTime]::UtcNow.ToString('o')}
$taskSummary | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $taskEvidence 'seed-result.json') -Encoding utf8
$taskSummary | ConvertTo-Json
