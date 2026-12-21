$svc = [ordered]@{ "discovery"=8761; "customer"=8056; "ebank-service"=8057; "ebank-bot"=8058; "credit"=8059; "analytics"=8060; "gateway"=9999; "keycloak"=8080; "angular"=4200 }
foreach ($k in $svc.Keys) {
  $ok = Get-NetTCPConnection -LocalPort $svc[$k] -State Listen -ErrorAction SilentlyContinue
  "{0,-14} {1,5} : {2}" -f $k, $svc[$k], $(if ($ok) { "OK" } else { "ARRETE" })
}