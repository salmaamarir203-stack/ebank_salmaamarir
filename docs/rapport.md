# Rapport de projet - EBank Microservices

## Objectif

Concevoir une application bancaire distribuée avec des microservices Spring, découverte Eureka, routage Gateway, communication OpenFeign avec circuit breaker, outils MCP, chatbot Spring AI et interface Angular.

## Architecture

```mermaid
flowchart LR
    Angular[Angular 21] --> Gateway[Gateway :9999]
    Gateway --> Customer[Customer Service :8056]
    Gateway --> EBank[EBank Service :8057]
    Gateway --> Bot[EBank Bot :8058]
    Customer --> Eureka[Discovery :8761]
    EBank --> Eureka
    Bot --> Eureka
    Gateway --> Eureka
    EBank -->|OpenFeign + Resilience4J| Customer
    Customer -->|MCP tools| Bot
    EBank -->|MCP tools| Bot
    Bot --> OpenAI[OpenAI API]
    Telegram[Telegram] --> Bot
    Discord[Discord] --> Bot
```

## Technologies

- Java 21, Spring Boot 3.5.10, Spring Cloud 2025.0.0
- Spring AI 1.1.2, OpenAI, MCP Streamable HTTP
- Eureka, Gateway, OpenFeign, Resilience4J
- H2, Spring Data JPA, Swagger UI
- Angular 21, Bootstrap 5, Bootstrap Icons, ngx-markdown
- Telegram Bots 9.2.0, JDA 6.1.1

The Telegram integration uses the current long-polling consumer API. Discord uses JDA's message listener API.

## Services et ports

| Module | Port | Rôle |
|---|---:|---|
| discovery-service | 8761 | Registre Eureka |
| customer-service | 8056 | API client et serveur MCP |
| ebank-service | 8057 | API comptes, Feign, circuit breaker et serveur MCP |
| gateway-service | 9999 | Routage et CORS |
| ebank-bot | 8058 | Chatbot REST/SSE, client MCP, Telegram et Discord |
| angular-front | 4200 | Interface comptes et chatbot |

## Sécurité et configuration

Les clés et tokens sont des variables d'environnement, jamais enregistrées dans le dépôt:

- `OPENAI_API_KEY`
- `TELEGRAM_BOT_TOKEN` (facultatif)
- `DISCORD_BOT_TOKEN` (facultatif)

Le bot Telegram/Discord ne démarre que si son token correspondant est configuré. Les identifiants de conversation sont distincts par utilisateur/canal pour séparer la mémoire.

## Vérifications réalisées

- Compilation Maven de tous les modules.
- Build de production Angular.
- Eureka, Customer, EBank, Gateway et chatbot vérifiés par HTTP.
- Routes Gateway pour Customer, EBank et chatbot vérifiées.
- Réponse chatbot et endpoint SSE testés.
- Les deux serveurs MCP sont initialisés par le client et enregistrent leurs outils.

## Tests de démonstration à capturer

- Tableau Eureka montrant les services UP.
- Swagger UI Customer et EBank.
- Postman : endpoints REST, chatbot et collection MCP.
- Circuit breaker : arrêter Customer, appeler les comptes, montrer le fallback, puis redémarrer Customer.
- Chatbot : liste clients, comptes client 1, création compte et question hors domaine.
- Interface Angular `/accounts` et `/bot`.
- MCP Inspector ou Postman MCP montrant `tools/list`.
- Telegram et Discord après configuration des bots et des tokens.

## Limites de validation

La connexion réelle aux comptes Telegram et Discord dépend de la création des bots, de l'activation des intents nécessaires et de la configuration locale des tokens. Les captures de démonstration et la publication dans le dépôt Git distant doivent être effectuées avec les comptes de l'étudiante.
