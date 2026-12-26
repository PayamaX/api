$paxTag = & (Join-Path (Join-Path (Split-Path -Parent $PSScriptRoot) "scripts") "tag.ps1") -Repo $PSScriptRoot
$savedPaxTag = $env:PAX_TAG
$env:PAX_TAG = $paxTag

$env:PAX_TAG

try {
	docker compose rm -sfv pgdb
	docker compose up -d
}
finally {
	$env:PAX_TAG = $savedPaxTag
}
