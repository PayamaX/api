$ErrorActionPreference = "Stop"

$apiRoot = $PSScriptRoot
$parentRoot = Split-Path -Parent $apiRoot
$svcRoot = Join-Path $parentRoot "svc-pax"
$amnRoot = Join-Path $parentRoot "amn-pax"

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
