param([switch]$Docker)
foreach ($p in 4200,8058,9999,8060,8059,8057,8056,8761) {
  Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue |
    ForEach-Object { Stop-Process -Id $_.OwningProcess -Force -ErrorAction SilentlyContinue }
}
if ($Docker) { docker stop kafka keycloak | Out-Null }
Write-Host "Services arretes."