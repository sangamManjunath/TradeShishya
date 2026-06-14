# Build and launch Electron desktop app
$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
Set-Location $Root

Write-Host "Edit config/credentials.properties before continuing." -ForegroundColor Yellow
$cred = Join-Path $Root "config\credentials.properties"
if (-not (Test-Path $cred)) {
    Copy-Item (Join-Path $Root "config\credentials.properties.example") $cred
}

Write-Host "Building backend..."
Set-Location (Join-Path $Root "backend")
mvn clean package -q

Write-Host "Building frontend into backend static..."
Set-Location (Join-Path $Root "frontend")
if (-not (Test-Path "node_modules")) { npm install }
npm run build
$staticDir = Join-Path $Root "backend\src\main\resources\static"
New-Item -ItemType Directory -Force -Path $staticDir | Out-Null
Copy-Item -Path "dist\*" -Destination $staticDir -Recurse -Force

Write-Host "Repackaging backend with UI..."
Set-Location (Join-Path $Root "backend")
mvn package -q -DskipTests

Write-Host "Starting Electron..."
Set-Location (Join-Path $Root "electron")
if (-not (Test-Path "node_modules")) { npm install }
npm start
