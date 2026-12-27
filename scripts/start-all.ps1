$root = Split-Path -Parent $PSScriptRoot

function Test-Port($port) {
  [bool](Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue)
}
function Wait-Port($port, $name, $timeout = 240) {
  $t = 0
  while (-not (Test-Port $port) -and $t -lt $timeout) { Start-Sleep 3; $t += 3 }
  if (Test-Port $port) { Write-Host "  OK     $name ($port)" -ForegroundColor Green }
  else { Write-Host "  ECHEC  $name ($port) : regarde sa fenetre" -ForegroundColor Red }
}
function Start-Svc($dossier, $port, $name) {
  if (Test-Port $port) { Write-Host "  deja lance : $name ($port)"; return }
  Write-Host "Demarrage de $name ..."
  Start-Process powershell -WorkingDirectory "$root\$dossier" -ArgumentList "-NoExit","-Command","`$Host.UI.RawUI.WindowTitle='$name'; .\mvnw.cmd spring-boot:run"
  Wait-Port $port $name
}

Write-Host "== Docker ==" -ForegroundColor Cyan
docker info *> $null
if ($LASTEXITCODE -ne 0) {
  Write-Host "Lancement de Docker Desktop (1 a 2 minutes) ..."
  if (Test-Path "C:\Program Files\Docker\Docker\Docker Desktop.exe") { Start-Process "C:\Program Files\Docker\Docker\Docker Desktop.exe" } else { Write-Host "Ouvre Docker Desktop a la main (menu Demarrer). J attends..." -ForegroundColor Yellow }
  do { Start-Sleep 5; docker info *> $null } until ($LASTEXITCODE -eq 0)
}
docker inspect keycloak kafka *> $null; if ($LASTEXITCODE -eq 0) { docker start keycloak kafka | Out-Null } else { docker compose -f "$root\docker-compose.yml" up -d }

Write-Host "Attente de Keycloak ..."
$t = 0
while ($t -lt 240) {
  try { Invoke-RestMethod http://localhost:8080/realms/ebank/.well-known/openid-configuration | Out-Null; Write-Host "  OK     Keycloak (8080)" -ForegroundColor Green; break }
  catch { Start-Sleep 5; $t += 5 }
}

Write-Host "== Services ==" -ForegroundColor Cyan
if (-not $env:TELEGRAM_BOT_TOKEN) { Write-Host "TELEGRAM_BOT_TOKEN absent : le bot demarrera sans Telegram" -ForegroundColor Yellow }
Start-Svc "config-service"    8888 "config-service"
Start-Svc "discovery-service" 8761 "discovery-service"
Start-Svc "customer-service"  8056 "customer-service"
Start-Svc "ebank-service"     8057 "ebank-service"
Start-Svc "credit-service"    8059 "credit-service"
Start-Svc "analytics-service" 8060 "analytics-service"
Start-Svc "releves-service"   8061 "releves-service"
Start-Svc "gateway-service"   9999 "gateway-service"
Start-Svc "ebank-bot"         8058 "ebank-bot"

if (Test-Port 4200) { Write-Host "  deja lance : angular (4200)" }
else {
  Write-Host "Demarrage de Angular ..."
  Start-Process powershell -WorkingDirectory "$root\angular-front" -ArgumentList "-NoExit","-Command","npm start"
  Wait-Port 4200 "angular"
}
Write-Host "Termine. Ouvre http://localhost:4200" -ForegroundColor Cyan
