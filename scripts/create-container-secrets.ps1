$ErrorActionPreference = "Stop"

$secretDirectory = Join-Path (Split-Path -Parent $PSScriptRoot) "secrets"
New-Item -ItemType Directory -Force -Path $secretDirectory | Out-Null

foreach ($name in @("db_password", "jwt_secret")) {
    $bytes = New-Object byte[] 48
    $generator = [Security.Cryptography.RandomNumberGenerator]::Create()
    try {
        $generator.GetBytes($bytes)
    }
    finally {
        $generator.Dispose()
    }
    $value = [Convert]::ToBase64String($bytes)
    $path = Join-Path $secretDirectory "$name.txt"
    [System.IO.File]::WriteAllText($path, $value, [System.Text.Encoding]::ASCII)
    Write-Output "Created $path"
}
