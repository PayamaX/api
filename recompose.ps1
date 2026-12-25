# Recreates this whole stack. The work is done by recompose.ps1 in the workspace folder.
& (Join-Path (Split-Path -Parent $PSScriptRoot) "recompose.ps1") $PSScriptRoot "*"
exit $LASTEXITCODE
