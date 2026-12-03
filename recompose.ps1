$ErrorActionPreference = "Stop"

$adminRoot = $PSScriptRoot
$svcRoot = Join-Path (Split-Path -Parent $adminRoot) "svc-pax"

Push-Location $adminRoot
try {
	& (Join-Path $adminRoot "docker.ps1")
	if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
finally {
	Pop-Location
}

Push-Location $svcRoot
try {
	& (Join-Path $svcRoot "recompose.ps1") -c pax_api
	if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
finally {
	Pop-Location
}
