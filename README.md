# Projet E-Bank : demandes de crédit, chatbot Telegram via MCP, analyse Kafka, Keycloak

Application bancaire en microservices (Spring Boot, Spring Cloud, Spring AI MCP, Kafka Streams, Keycloak, Angular).

Fonctionnalités :
- **Demandes de crédit** déposées depuis Angular **ou** depuis un chatbot Telegram (outil MCP), traitées par un conseiller (accepter / refuser avec motif).
- **Analyse des opérations en temps réel** : ebank-service publie chaque opération dans Kafka, un microservice Kafka Streams calcule les indicateurs, un tableau de bord Angular les affiche et se met à jour automatiquement.
- **Sécurité** : connexion Angular avec Keycloak (OpenID Connect), API protégées par OAuth 2.0 / Spring Security, droits appliqués côté serveur.
- **Extension choisie : suivi des demandes via Telegram** (outil MCP `consulterMesDemandes`, commande `/statut`).

---

## 1. Architecture

![Schéma d'architecture](docs/screens/00-architecture.png)
Version simplifiée (Mermaid, affichée directement par GitHub / GitLab) :

```mermaid
flowchart TB
    KC["Keycloak :8080<br/>connexion + roles CLIENT / CONSEILLER"]

    subgraph Utilisateurs
        A["Angular :4200<br/>client1 / conseiller1"]
        T["Telegram"]
    end

    GW["API Gateway :9999"]
    CR["credit-service :8059<br/>demandes de credit"]

    BOT["ebank-bot :8058<br/>boutons Confirmer / Annuler"]
    EB["ebank-service :8057<br/>comptes + outil MCP"]

    K[("Kafka<br/>bank-operations")]
    AN["analytics-service :8060<br/>Kafka Streams"]

    A -- "1. login" --> KC
    A -- "Parcours Angular : depot" --> GW
    GW --> CR
    GW --> AN

    T -- "/credit puis clic Confirmer" --> BOT
    BOT -- "appel outil MCP" --> EB
    EB -- "depot Telegram" --> CR
    CR -- "reference" --> BOT
    BOT -- "reference" --> T

    EB -- "evenement par operation" --> K
    K --> AN

    CR -. "verifie le token" .-> KC
    AN -. "verifie le token" .-> KC
```

### Services

| Service | Port | Rôle |
|---|---|---|
| discovery-service | 8761 | Eureka (registre des services) |
| customer-service | 8056 | Clients (serveur MCP) |
| ebank-service | 8057 | Comptes, opérations, publication Kafka, serveur MCP (outils crédit) |
| ebank-bot | 8058 | Bot Telegram (boutons Confirmer / Annuler), client MCP |
| credit-service | 8059 | Demandes de crédit, base H2 propre |
| analytics-service | 8060 | Kafka Streams : statistiques des opérations |
| gateway-service | 9999 | API Gateway (routes par nom de service Eureka) |
| Keycloak | 8080 | Realm `ebank`, OpenID Connect |
| Angular | 4200 | Interface client et conseiller |
| Kafka | 9092 | Topic `bank-operations` |

### Les deux parcours de dépôt
- **Angular** : le client connecté (JWT Keycloak) saisit le montant et la durée, confirme, et reçoit la référence `CR-...`.
- **Telegram via MCP** :
  1. Le client génère un code dans Angular (menu « Lier Telegram »), avec sa session authentifiée.
  2. Il envoie `/lier CODE` au bot : le chat Telegram est associé à son identité E-Bank.
  3. `/credit` : le bot demande le montant et la durée, puis affiche un récapitulatif avec les boutons **Confirmer** et **Annuler**.
  4. **Seul le clic sur Confirmer** appelle l'outil MCP `deposerDemandeCredit` (depuis le code du bot). Le LLM n'a pas accès à cet outil. Sans clic, aucune demande n'est créée.
  5. Le bot renvoie la référence au client.

Les deux canaux sont validés par le même microservice (credit-service) et rattachés à l'identité vérifiée du client. Toute demande enregistrée apparaît dans l'espace Angular du client.

### Rôle de Keycloak
Connexion Angular en OIDC (PKCE). credit-service et analytics-service sont des resource servers Spring Security : le JWT est validé (issuer `http://localhost:8080/realms/ebank`), les rôles du claim `realm_access.roles` deviennent `ROLE_CLIENT` / `ROLE_CONSEILLER`.

| Rôle | Droits |
|---|---|
| CLIENT | Déposer une demande, consulter **uniquement ses propres** demandes, lier son Telegram |
| CONSEILLER | Lister et traiter toutes les demandes, tableau de bord des demandes, statistiques des opérations |

### API principales (via la gateway : `http://localhost:9999/<SERVICE>/...`)

| Méthode et chemin | Rôle requis |
|---|---|
| `POST /CREDIT/api/credits` | CLIENT |
| `GET /CREDIT/api/credits/mine` | CLIENT |
| `GET /CREDIT/api/credits` | CONSEILLER |
| `PUT /CREDIT/api/credits/{reference}/accept` et `/reject` | CONSEILLER |
| `POST /CREDIT/api/telegram/link-code` | CLIENT |
| `GET /ANALYTICS-SERVICE/api/analytics/stats` | CONSEILLER |
| `POST /EBANK-SERVICE/operations/simulate?count=10` | Génération d'opérations fictives (démo) |

Les routes `/internal/**` de credit-service sont réservées au bot et à l'outil MCP (clé interne `X-Internal-Key`).

---

## 2. Prérequis

Java 21, Node.js, Docker Desktop. Les commandes sont en Windows PowerShell.

## 3. Lancement

1. Docker : `docker start keycloak kafka` (attendre environ 1 minute pour Keycloak).
2. Dans cet ordre, une fenêtre PowerShell par service, en attendant `Started ...` à chaque fois :
   discovery-service, customer-service, ebank-service, credit-service, analytics-service, gateway-service.
   ```powershell
   cd <dossier-du-service>
   .\mvnw.cmd spring-boot:run
   ```
3. Bot Telegram. Le token n'est **jamais** écrit dans un fichier du projet : il est passé par variable d'environnement.
   ```powershell
   cd ebank-bot
   $env:TELEGRAM_BOT_TOKEN = "<token obtenu via @BotFather>"
   .\mvnw.cmd spring-boot:run
   ```
   Attendre `Telegram bot long polling started`.
4. Angular :
   ```powershell
   cd angular-front
   npm start
   ```
   puis ouvrir http://localhost:4200.
5. Vérifier que tout tourne :
   ```powershell
   foreach ($p in 8761,8056,8057,8058,8059,8060,9999,8080,4200) {
     "$p : " + $(if (Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue) {"OK"} else {"ARRETE"})
   }
   ```

Remarques :
- La base de credit-service est H2 en mémoire : elle est vide à chaque redémarrage (il faut alors refaire `/lier`).
- analytics-service ne compte que les opérations arrivées après son démarrage.
- Un service lancé deux fois affiche `Port ... was already in use` : c'est qu'il tourne déjà.
- Le bot ne démarre que si customer-service (8056) et ebank-service (8057) répondent.

## 4. Comptes de démonstration (données fictives)

| Utilisateur | Rôle | Mot de passe |
|---|---|---|
| client1 | CLIENT | `client1` |
| client2 | CLIENT | `client2` |
| conseiller1 | CONSEILLER | `conseiller1` |

Fonction PowerShell pour obtenir un token (tests d'API) :
```powershell
function Get-Token($user) {
  (Invoke-RestMethod -Method Post -Uri http://localhost:8080/realms/ebank/protocol/openid-connect/token -Body @{client_id="angular-front";grant_type="password";username=$user;password=$user}).access_token
}
```

---

## 5. Scénarios à tester

### A. Démonstration principale : un client, deux canaux, un conseiller

1. **client1** : Angular, menu « Déposer un crédit » (ex. 15000 MAD, 12 mois). Une référence `CR-...` s'affiche.
2. **client1** : menu « Lier Telegram » génère un code. Dans Telegram : `/lier CODE`, puis `/credit`, `20000`, `18`, bouton **Confirmer**. Le bot renvoie la référence.

![Dépôt Telegram et suivi du statut](docs/screens/06-telegram-depot-et-statut.png)
3. **client1** : « Mes demandes » affiche les demandes des deux canaux (ANGULAR et TELEGRAM), statut EN_ATTENTE.

![Mes demandes en attente](docs/screens/02-mes-demandes-en-attente.png)
4. **conseiller1** : « Tableau de bord » affiche toutes les demandes, les compteurs (en attente, acceptées, refusées), le délai moyen de décision et le filtre sur la période de dépôt. Il traite la demande issue de Telegram (accepter ou refuser, avec motif).

![Tableau de bord conseiller](docs/screens/03-tableau-de-bord-conseiller.png)
5. **client1** : « Mes demandes » affiche le nouveau statut ; `/statut` dans Telegram aussi.

![Demandes acceptées côté client](docs/screens/07-mes-demandes-acceptees.png)
### B. Contrôle des droits côté serveur

```powershell
$h1 = @{ Authorization = "Bearer $(Get-Token 'client1')" }
$h2 = @{ Authorization = "Bearer $(Get-Token 'client2')" }

# client2 ne voit que ses propres demandes (jamais celles de client1)
Invoke-RestMethod http://localhost:8059/api/credits/mine -Headers $h2

# client1 ne peut pas lister toutes les demandes : 403
try { Invoke-RestMethod http://localhost:8059/api/credits -Headers $h1 } catch { $_.Exception.Response.StatusCode.value__ }

# client1 ne peut pas décider (accepter / refuser) : 403
try { Invoke-RestMethod -Method Put -Uri http://localhost:8059/api/credits/CR-XXXX/accept -Headers $h1 -ContentType "application/json" -Body '{"motif":"test"}' } catch { $_.Exception.Response.StatusCode.value__ }

# client1 n'a pas accès aux statistiques : 403 ; sans token : 401
$u = "http://localhost:9999/ANALYTICS-SERVICE/api/analytics/stats"
try { Invoke-RestMethod $u -Headers $h1 } catch { $_.Exception.Response.StatusCode.value__ }
try { Invoke-RestMethod $u } catch { $_.Exception.Response.StatusCode.value__ }
```
Résultats attendus : `403`, `403`, `403`, `401`. Remplacer `CR-XXXX` par une référence existante.

### C. Dépôt Telegram interrompu avant confirmation

Dans Telegram : `/credit`, `7777`, `9`, puis **ne pas cliquer** sur Confirmer. Dans « Mes demandes » (ou `GET /api/credits/mine`), aucune demande de 7777 n'existe. La commande `/annuler` abandonne aussi la demande en cours.

### D. Analyse des opérations en temps réel (Kafka)

1. Se connecter en **conseiller1**, ouvrir « Operations ».
2. Cliquer « Generer 10 operations » (ou `POST http://localhost:8057/operations/simulate?count=10`).
3. Le nombre d'opérations, les cumuls des débits et des crédits, et le tableau par compte et par minute se mettent à jour toutes les 3 secondes, sans recharger la page.

![Tableau de bord des opérations en temps réel](docs/screens/04-operations-kafka-temps-reel.png)
Lire directement le topic Kafka :
```powershell
docker exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic bank-operations --from-beginning --max-messages 3
```
Chaque événement contient `operationId`, `accountId`, `type` (DEBIT / CREDIT), `amount`, `balanceAfter`, `occurredAt`.

### E. Extension : suivi des demandes via Telegram (MCP)

Dans Telegram, `/statut` affiche les demandes du client lié : référence, montant, durée, statut et motif de la décision. L'outil MCP `consulterMesDemandes` est appelé par le code du bot avec le `chatId` du chat : un client ne voit jamais les demandes d'un autre. Sans liaison, le bot invite à faire `/lier CODE`. Si credit-service est arrêté, le bot répond que le service est indisponible, sans enregistrer quoi que ce soit.

(Voir la capture du scénario A, étape 2 : `/statut` en bas de la conversation.)

---

## 6. Autres écrans

Assistant bancaire (chatbot Angular existant, outils MCP des clients et des comptes) :

![Assistant bancaire](docs/screens/05-assistant-bancaire.png)

Liste des comptes bancaires (ebank-service) :

![Comptes bancaires](docs/screens/01-comptes.png)

---

## 7. Sécurité du dépôt

- Le token du bot Telegram ne doit jamais être commité : il est lu depuis la variable d'environnement `TELEGRAM_BOT_TOKEN`.
- La clé interne `ebank-secret-2026` et les mots de passe des comptes de démonstration ne servent que pour des données fictives.

---

## 8. Relevés mensuels (Spring Batch)

`releves-service` (port 8061) : ItemReader (comptes et opérations du mois), ItemProcessor (soldes et totaux), ItemWriter (unicité compte + mois). Planifié le 1er de chaque mois. Association de démonstration : client1 = client 1, client2 = client 2.

Démonstration : voir les commandes `POST /operations/demo?mois=AAAA-MM` puis `POST /api/releves/generer?mois=AAAA-MM` (rôle CONSEILLER). Relancer la seconde commande donne `nouveaux: 0`.

Les comptes d'ebank-service sont en mémoire : après son redémarrage, supprimer `releves-service/data`.

## 9. Lancement sur une nouvelle machine

1. Lancer Keycloak et Kafka : `docker compose up -d` (le realm ebank et les comptes de demonstration sont importes). Ne pas executer `docker start keycloak kafka`.
2. Avant de lancer ebank-bot, definir les variables d'environnement `GROQ_API_KEY` (obligatoire) et `TELEGRAM_BOT_TOKEN` (pour Telegram).
3. Administration Keycloak : admin / admin (demonstration uniquement).

## 10. Config Service

`config-service` (port 8888) fournit la configuration commune (dossier `src/main/resources/config`). Il demarre avant les autres services. Les fichiers locaux restent en secours s'il est arrete. Verification : http://localhost:8888/RELEVES/default

## 11. Securite de la gateway

La gateway valide le token Keycloak. Comptes, operations, clients, statistiques et assistant web sont reserves au CONSEILLER ; `/internal` et `/mcp` ne sont pas accessibles par la gateway.

Limite connue : les ports directs des services (8056, 8057, 8058) restent ouverts sur la machine locale.
