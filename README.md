# EBank Microservices

## Modules

- `discovery-service`: Eureka on port 8761
- `customer-service`: REST and MCP server on port 8056
- `ebank-service`: REST, OpenFeign, Resilience4J and MCP server on port 8057
- `gateway-service`: Spring Cloud Gateway on port 9999
- `ebank-bot`: Spring AI chatbot and MCP client on port 8058
- `angular-front`: Angular 21 frontend on port 4200

## Startup order

1. Discovery
2. Customer
3. EBank
4. Gateway
5. EBank Bot
6. Angular

## Environment variables

Configure these variables outside source code:

- `OPENAI_API_KEY`
- `DISCORD_BOT_TOKEN` (optional)
- `TELEGRAM_BOT_TOKEN` (optional)

In IntelliJ, open **Run → Edit Configurations → Environment variables** for `EbankBotApplication`. Do not put credentials in `application.properties` or commit them. Telegram and Discord integrations remain disabled until their bot tokens are configured. Discord also requires the Message Content Intent to be enabled in the Discord Developer Portal.

## Run

```powershell
mvn package
java -jar discovery-service\target\discovery-service-0.0.1-SNAPSHOT.jar
java -jar customer-service\target\customer-service-0.0.1-SNAPSHOT.jar
java -jar ebank-service\target\ebank-service-0.0.1-SNAPSHOT.jar
java -jar gateway-service\target\gateway-service-0.0.1-SNAPSHOT.jar
java -jar ebank-bot\target\ebank-bot-0.0.1-SNAPSHOT.jar
```

Angular:

```powershell
cd angular-front
npx ng serve --host 0.0.0.0 --port 4200
```

## URLs

- Eureka: http://localhost:8761
- Customer Swagger: http://localhost:8056/swagger-ui/index.html
- EBank Swagger: http://localhost:8057/swagger-ui/index.html
- Customer gateway: http://localhost:9999/CUSTOMER-SERVICE/customers
- EBank gateway: http://localhost:9999/EBANK-SERVICE/accounts
- Chat: http://localhost:8058/chat?query=liste%20les%20clients
- Chat stream: http://localhost:8058/chatStream?query=liste%20les%20clients
- Angular: http://localhost:4200
