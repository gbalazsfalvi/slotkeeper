#requires -Version 7.4
<# .SYNOPSIS Verifies offline private-material admission without running Java or Docker. #>
param([string]$LauncherPath=(Join-Path $PSScriptRoot '../../slotkeeper.ps1'))
Set-StrictMode -Version Latest
$ErrorActionPreference='Stop'
$tokens=$null; $errors=$null
$tree=[Management.Automation.Language.Parser]::ParseFile([IO.Path]::GetFullPath($LauncherPath),[ref]$tokens,[ref]$errors)
if($errors.Count) { throw 'Launcher syntax is invalid.' }
$function=$tree.FindAll({param($node) $node -is [Management.Automation.Language.FunctionDefinitionAst] -and $node.Name -eq 'Assert-PqcMaterial'},$false)
if($function.Count -ne 1) { throw 'Required offline material admission is missing: Assert-PqcMaterial.' }
Invoke-Expression $function[0].Extent.Text
$repository=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$fixture=Join-Path $repository ('.local/material-tests/'+[guid]::NewGuid().ToString('N'))
[IO.Directory]::CreateDirectory($fixture) | Out-Null
$names=@('issuer/identity.p12','issuer/trust.p12','issuer/signing.key','receiver1/identity.p12','receiver1/trust.p12','receiver1/signing.pub','receiver2/identity.p12','receiver2/trust.p12','receiver2/signing.pub','health/identity.p12','health/trust.p12')
$results=[Collections.Generic.List[object]]::new()
function Expect-Refusal([string]$Name,[scriptblock]$Operation) {
    $refused=$false
    try { & $Operation } catch { $refused=$true }
    if(-not $refused) { throw "Material boundary accepted $Name." }
    $results.Add(@{case=$Name;outcome='PASS'})
}
Expect-Refusal 'missing-material' { Assert-PqcMaterial (Join-Path $fixture 'absent') }
$lines=@()
foreach($name in $names) {
    $path=Join-Path $fixture $name
    [IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($path)) | Out-Null
    [IO.File]::WriteAllText($path,'synthetic-public-fixture-bytes')
    $lines+=((Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash.ToLowerInvariant()+'  '+$name)
}
$marker=Join-Path $fixture 'complete.sha256'
[IO.File]::WriteAllLines($marker,$lines)
Assert-PqcMaterial $fixture
$results.Add(@{case='complete-owned-inventory';outcome='PASS'})
[IO.File]::AppendAllText((Join-Path $fixture 'issuer/signing.key'),'changed')
Expect-Refusal 'mismatched-key-file' { Assert-PqcMaterial $fixture }
[IO.File]::WriteAllText((Join-Path $fixture 'issuer/signing.key'),'synthetic-public-fixture-bytes')
[IO.File]::WriteAllLines($marker,$lines[0..9])
Expect-Refusal 'truncated-inventory' { Assert-PqcMaterial $fixture }
[IO.File]::WriteAllLines($marker,($lines+('0'*64+'  ../outside.key')))
Expect-Refusal 'escaping-inventory-path' { Assert-PqcMaterial $fixture }
$definitions=$tree.FindAll({param($node) $node -is [Management.Automation.Language.FunctionDefinitionAst] -and $node.Name -in @('New-Secret','Save-LocalConfiguration','Read-LocalConfiguration')},$false)
if($definitions.Count -ne 3) { throw 'Required private configuration capabilities are missing.' }
foreach($definition in $definitions) { Invoke-Expression $definition.Extent.Text }
$projectRoot=Join-Path $fixture 'checkout'
$runtimeDirectory=Join-Path $projectRoot '.local/runtime'
[IO.Directory]::CreateDirectory($runtimeDirectory) | Out-Null
$environmentFile=Join-Path $runtimeDirectory 'compose.env'
$utf8=[Text.UTF8Encoding]::new($false)
$Port=4196; $DatabasePort=55429
$explicitHttpPort=$true; $explicitDatabasePort=$true
$configuration=Read-LocalConfiguration
if($configuration.SLOTKEEPER_HTTP_PORT -ne '4196' -or $configuration.SLOTKEEPER_APP2_PORT -ne '4198' -or $configuration.SLOTKEEPER_TRAINING_PORT -ne '4199' -or $configuration.SLOTKEEPER_DATABASE_PORT -ne '55429') { throw 'Custom loopback ports were not bound to the owned configuration.' }
$results.Add(@{case='chosen-loopback-ports';outcome='PASS'})
$restored=Read-LocalConfiguration
if($configuration.SLOTKEEPER_OWNER_PASSWORD -cne $restored.SLOTKEEPER_OWNER_PASSWORD -or $configuration.SLOTKEEPER_ISSUER_PASSWORD -cne $restored.SLOTKEEPER_ISSUER_PASSWORD) { throw 'A repeated configuration read rotated private credentials.' }
$results.Add(@{case='stable-owned-credentials';outcome='PASS'})
$Port=4200
Expect-Refusal 'silent-port-relocation' { Read-LocalConfiguration | Out-Null }
$Port=4196
[IO.File]::AppendAllText($environmentFile,"SLOTKEEPER_UNEXPECTED=foreign`n")
Expect-Refusal 'unrecognized-private-configuration-key' { Read-LocalConfiguration | Out-Null }
$results | ConvertTo-Json -Depth 3 | Set-Content (Join-Path $fixture 'results.json')
Write-Output "$($results.Count) offline private-material boundaries passed."
