$ErrorActionPreference = "Stop"

$apiRoot = $PSScriptRoot
$parentRoot = Split-Path -Parent $apiRoot
$svcRoot = Join-Path $parentRoot "svc-pax"
$amnRoot = Join-Path $parentRoot "amn-pax"

# Each folder tags its images with its own branch. With different tags, svc-pax and amn-pax
# would run an older API image instead of the one built here.
$tagScript = Join-Path $parentRoot "scripts/tag.ps1"
$tags = [ordered]@{}
foreach ($root in $apiRoot, $svcRoot, $amnRoot) {
	$tags[(Split-Path -Leaf $root)] = & $tagScript -Repo $root
}
if (@($tags.Values | Select-Object -Unique).Count -ne 1) {
	$list = ($tags.GetEnumerator() | ForEach-Object { "$($_.Key) is '$($_.Value)'" }) -join ", "
	throw "PAX_TAG differs between folders: $list. Check out the same branch in all of them, then run this again."
}

# Build ghcr.io/payamax/api-local:<tag>.
Push-Location $apiRoot
try {
	& (Join-Path $apiRoot "docker.ps1")
	if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
finally {
	Pop-Location
}

# svc-pax's pax_api builds api-go on the local image (PAX_IMAGES_SUFFIX=local).
Push-Location $svcRoot
try {
	& (Join-Path $svcRoot "recompose.ps1") -c pax_api
	if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
finally {
	Pop-Location
}

# amn-pax's stack runs the api-go image built above.
Push-Location $amnRoot
try {
	& (Join-Path $amnRoot "recompose.ps1")
	if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
finally {
	Pop-Location
}
