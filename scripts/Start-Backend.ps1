[CmdletBinding()]
param(
    [string]$Maven = '',
    [switch]$Verify,
    [switch]$Package,
    [switch]$RunJar
)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
$settings = Join-Path $PSScriptRoot 'local.env.ps1'
if (!(Test-Path -LiteralPath $settings)) {
    throw 'Copy scripts/local.env.ps1.example to scripts/local.env.ps1 and configure your local database.'
}

. $settings
if ($env:DB_PASSWORD -eq 'REPLACE_WITH_YOUR_POSTGRES_ROLE_PASSWORD') {
    throw 'Set DB_PASSWORD in scripts/local.env.ps1 before starting Frontline.'
}
if (!$env:JAVA_HOME -or !(Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    throw 'Set JAVA_HOME to an installed Java 21 JDK.'
}
if ($Verify -and ($Package -or $RunJar)) {
    throw 'Choose -Verify, -Package, or -RunJar.'
}
if ($Package -and $RunJar) {
    throw 'Run -Package first, then use -RunJar in a separate command.'
}

$localData = Join-Path $repo '.frontline-local'
New-Item -ItemType Directory -Path $localData -Force | Out-Null
$keyPath = Join-Path $localData 'jwt.key'
if (!(Test-Path -LiteralPath $keyPath)) {
    $bytes = [byte[]]::new(48)
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $random.GetBytes($bytes) } finally { $random.Dispose() }
    $key = [Convert]::ToBase64String($bytes)
    try {
        $stream = [IO.File]::Open($keyPath, [IO.FileMode]::CreateNew, [IO.FileAccess]::Write)
        try {
            $encoded = [Text.Encoding]::UTF8.GetBytes($key)
            $stream.Write($encoded, 0, $encoded.Length)
        } finally { $stream.Dispose() }
    } catch [IO.IOException] {
        if (!(Test-Path -LiteralPath $keyPath)) { throw }
    }
}
$env:JWT_SECRET = [IO.File]::ReadAllText($keyPath).Trim()
$env:FRONTLINE_LOCAL_MAIL_DIRECTORY = Join-Path $localData 'mail'

if (!$Maven) { $Maven = Join-Path $repo 'mvnw.cmd' }
Push-Location -LiteralPath $repo
try {
    if ($Verify) {
        $env:DB_URL = 'jdbc:postgresql://127.0.0.1:5432/frontline_test'
        $env:FRONTLINE_DEMO_ENABLED = 'false'
        Remove-Item Env:SPRING_PROFILES_ACTIVE -ErrorAction SilentlyContinue
        & $Maven clean verify
    } elseif ($Package) {
        & $Maven '-DskipTests' package
    } elseif ($RunJar) {
        $jar = Join-Path $repo 'target\frontline-0.0.1-SNAPSHOT.jar'
        if (!(Test-Path -LiteralPath $jar)) { throw 'Run .\scripts\Start-Backend.ps1 -Package first.' }
        & (Join-Path $env:JAVA_HOME 'bin\java.exe') -jar $jar
    } else {
        & $Maven spring-boot:run
    }
    if ($LASTEXITCODE -ne 0) { throw "Frontline command exited with code $LASTEXITCODE." }
} finally {
    Pop-Location
}
