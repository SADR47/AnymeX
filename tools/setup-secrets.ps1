# One-time setup for AnymeX. Run from the repo folder:
#   powershell -ExecutionPolicy Bypass -File tools\setup-secrets.ps1
# It never prints your secrets. Nothing it creates goes into git.

$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path $PSScriptRoot -Parent
Set-Location $repoRoot

function Read-Secret([string]$prompt) {
    $s = Read-Host -Prompt $prompt -AsSecureString
    [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($s))
}
function Set-RepoSecret([string]$name, [string]$value) {
    $value | gh secret set $name
    if ($LASTEXITCODE -ne 0) { throw "Could not set secret $name" }
    Write-Host "  set $name"
}

# 1. MAL Client ID -> local.properties + GitHub secret
$malId = Read-Secret 'Paste your MAL Client ID (hidden)'
if (-not $malId) { throw 'MAL Client ID is empty' }
$lp = Join-Path $repoRoot 'local.properties'
$lines = @()
if (Test-Path $lp) { $lines = Get-Content $lp | Where-Object { $_ -notmatch '^MAL_CLIENT_ID=' } }
$lines += "MAL_CLIENT_ID=$malId"
Set-Content -Path $lp -Value $lines -Encoding ascii
Write-Host '  saved MAL_CLIENT_ID to local.properties'
Set-RepoSecret 'MAL_CLIENT_ID' $malId

# 2. Signing key (made once; kept outside the repo)
$keyDir = Join-Path $env:USERPROFILE 'Documents\AnymeX-signing'
$jks = Join-Path $keyDir 'anymex-release.jks'
New-Item -ItemType Directory -Force $keyDir | Out-Null
if (Test-Path $jks) {
    Write-Host "Using existing key: $jks"
    $pw = Read-Secret 'Password of that existing key (hidden)'
} else {
    $pw = Read-Secret 'Choose a signing key password, at least 8 characters (hidden)'
    $pw2 = Read-Secret 'Type it again (hidden)'
    if ($pw -ne $pw2) { throw 'Passwords do not match' }
    if ($pw.Length -lt 8) { throw 'Password must be at least 8 characters' }
    & keytool -genkeypair -keystore $jks -storetype PKCS12 -alias anymex -keyalg RSA -keysize 4096 `
        -validity 10000 -dname 'CN=AnymeX' -storepass $pw -keypass $pw | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'keytool failed' }
    Write-Host "  created $jks"
}

Set-RepoSecret 'KEYSTORE_BASE64' ([Convert]::ToBase64String([IO.File]::ReadAllBytes($jks)))
Set-RepoSecret 'KEYSTORE_PASSWORD' $pw
Set-RepoSecret 'KEY_ALIAS' 'anymex'
Set-RepoSecret 'KEY_PASSWORD' $pw

Write-Host ''
Write-Host 'Done. Back up this folder somewhere safe (e.g. a USB stick or cloud drive):'
Write-Host "  $keyDir"
Write-Host 'and remember the password. Without them, future updates cannot install over the app.'
