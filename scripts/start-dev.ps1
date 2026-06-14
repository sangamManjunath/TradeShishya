# Sangam Trading AI - Development startup (Windows PowerShell)
# 1. Edit config/credentials.properties with your API_KEY and API_SECRET
# 2. Run this script from the project root

$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
Set-Location $Root

Write-Host "=== Sangam Trading AI (dev) ===" -ForegroundColor Cyan
$credFile = Join-Path $Root "config\credentials.properties"
if (Test-Path $credFile) {
    Write-Host "Credentials file: $credFile"
} else {
    Write-Host "WARNING: Create config/credentials.properties from config/credentials.properties.example" -ForegroundColor Yellow
}

# Build backend if JAR missing
$jar = Join-Path $Root "backend\target\trading212-ai-1.0.0.jar"
if (-not (Test-Path $jar)) {
    Write-Host "Building backend..."
    Set-Location (Join-Path $Root "backend")
    mvn clean package -q
    Set-Location $Root
}

Write-Host "Starting backend on http://127.0.0.1:8080 ..."
$backend = Start-Process -FilePath "java" -ArgumentList @(
    "-jar", $jar,
    "-Dapp.credentials.file=$credFile"
) -WorkingDirectory $Root -PassThru -WindowStyle Minimized

Start-Sleep -Seconds 8

Write-Host "Starting frontend on http://localhost:5173 ..."
$frontend = Start-Process -FilePath "npm" -ArgumentList "run", "dev" -WorkingDirectory (Join-Path $Root "frontend") -PassThru

Write-Host ""
Write-Host "Open http://localhost:5173 in your browser" -ForegroundColor Green
Write-Host "Or run Electron: cd electron && npm start (set SANGAM_DEV=1)" -ForegroundColor Green
Write-Host "Press Ctrl+C in this window to stop (backend PID $($backend.Id))" -ForegroundColor Gray

try {
    Wait-Process -Id $frontend.Id
} finally {
    Stop-Process -Id $backend.Id -Force -ErrorAction SilentlyContinue
}
