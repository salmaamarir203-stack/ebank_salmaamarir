package com.ma.ebankbot.telegram;

import com.ma.ebankbot.agent.EbankAiAgent;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendChatAction;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TelegramBotService implements LongPollingSingleThreadUpdateConsumer {

    private static final Logger logger = LoggerFactory.getLogger(TelegramBotService.class);
    private static final int TELEGRAM_MESSAGE_LIMIT = 4096;

    static class Draft {
        int step = 0;      // 0 = montant, 1 = durée, 2 = attente du clic
        double montant;
        int duree;
    }

    private final EbankAiAgent agent;
    private final ToolCallbackProvider tools;
    private final String token;
    private final String creditUrl;
    private final String internalKey;
    private final Map<String, Draft> drafts = new ConcurrentHashMap<>();
    private TelegramBotsLongPollingApplication botsApplication;
    private TelegramClient telegramClient;

    public TelegramBotService(EbankAiAgent agent,
                              ToolCallbackProvider tools,
                              @Value("${telegram.bot.token:}") String token,
                              @Value("${credit.url:http://localhost:8059}") String creditUrl,
                              @Value("${credit.internal-key:ebank-secret-2026}") String internalKey) {
        this.agent = agent;
        this.tools = tools;
        this.token = token;
        this.creditUrl = creditUrl;
        this.internalKey = internalKey;
    }

    @PostConstruct
    void start() {
        if (token == null || token.isBlank()) {
            logger.info("Telegram bot is disabled because TELEGRAM_BOT_TOKEN is not configured");
            return;
        }
        try {
            telegramClient = new OkHttpTelegramClient(token);
            botsApplication = new TelegramBotsLongPollingApplication();
            botsApplication.registerBot(token, this);
            logger.info("Telegram bot long polling started");
        } catch (Exception e) {
            telegramClient = null;
            botsApplication = null;
            logger.warn("Telegram bot NOT started (token invalide ?) : {}", e.getMessage());
        }
    }

    @Override
    public void consume(Update update) {
        if (telegramClient == null) {
            return;
        }
        String chatId = null;
        try {
            if (update.hasCallbackQuery()) {
                handleCallback(update.getCallbackQuery());
                return;
            }
            if (!update.hasMessage() || !update.getMessage().hasText()) {
                return;
            }
            chatId = update.getMessage().getChatId().toString();
            String text = update.getMessage().getText().trim();
            if (text.isEmpty()) {
                return;
            }

            String lower = text.toLowerCase();
            if (lower.equals("/annuler") || lower.equals("/cancel")) {
                drafts.remove(chatId);
                send(chatId, "Demande annulée. Rien n'a été envoyé.");
                return;
            }
            if (lower.startsWith("/start")) {
                send(chatId, "Bienvenue sur E-Bank.\n"
                        + "/lier CODE : associer ce compte Telegram à ton espace Angular\n"
                        + "/credit : déposer une demande de crédit\n"
                        + "/statut : voir le statut de tes demandes\n" + "/annuler : abandonner la demande en cours");
                return;
            }
            if (lower.equals("/statut")) { statut(chatId); return; }
            if (lower.startsWith("/lier")) {
                lier(chatId, text);
                return;
            }
            if (lower.startsWith("/credit")) {
                drafts.put(chatId, new Draft());
                send(chatId, "Quel montant veux-tu emprunter (en MAD) ?");
                return;
            }
            Draft d = drafts.get(chatId);
            if (d != null) {
                handleDraft(chatId, text, d);
                return;
            }

            telegramClient.execute(new SendChatAction(chatId, "typing"));
            String answer = agent.chat(text, "telegram-" + chatId);
            sendInChunks(chatId, answer == null || answer.isBlank() ? "Je ne sais pas." : answer);
        } catch (TelegramApiException e) {
            logger.error("Failed to reply to Telegram chat {}", chatId, e);
        } catch (RuntimeException e) {
            logger.error("Chatbot request failed for Telegram chat {}", chatId, e);
            if (chatId != null) {
                try {
                    send(chatId, "Désolé, le chatbot est temporairement indisponible.");
                } catch (TelegramApiException sendError) {
                    logger.error("Failed to send Telegram error response to chat {}", chatId, sendError);
                }
            }
        }
    }

    private void lier(String chatId, String text) throws TelegramApiException {
        String[] parts = text.split("\\s+");
        if (parts.length < 2) {
            send(chatId, "Utilise : /lier CODE (le code est affiché dans ton espace Angular).");
            return;
        }
        try {
            RestClient.create().post()
                    .uri(creditUrl + "/internal/telegram/link")
                    .header("X-Internal-Key", internalKey)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(Map.of("code", parts[1], "chatId", chatId))
                    .retrieve()
                    .toBodilessEntity();
            send(chatId, "Compte Telegram associé. Tape /credit pour déposer une demande.");
        } catch (Exception e) {
            logger.warn("Liaison Telegram refusée pour {} : {}", chatId, e.getMessage());
            send(chatId, "Code invalide ou expiré. Génère un nouveau code dans Angular.");
        }
    }

    private void handleDraft(String chatId, String text, Draft d) throws TelegramApiException {
        if (d.step == 0) {
            Double m = nombre(text);
            if (m == null || m < 1) {
                send(chatId, "Montant invalide. Écris un nombre, par exemple 20000.");
                return;
            }
            d.montant = m;
            d.step = 1;
            send(chatId, "Sur combien de mois ?");
        } else if (d.step == 1) {
            Double n = nombre(text);
            if (n == null || n < 1 || n != Math.floor(n)) {
                send(chatId, "Durée invalide. Écris un nombre entier de mois, par exemple 24.");
                return;
            }
            d.duree = n.intValue();
            d.step = 2;
            InlineKeyboardMarkup kb = InlineKeyboardMarkup.builder()
                    .keyboardRow(new InlineKeyboardRow(
                            InlineKeyboardButton.builder().text("Confirmer").callbackData("confirm").build(),
                            InlineKeyboardButton.builder().text("Annuler").callbackData("cancel").build()))
                    .build();
            telegramClient.execute(SendMessage.builder()
                    .chatId(chatId)
                    .text("Récapitulatif de ta demande :\nMontant : " + (long) d.montant + " MAD\nDurée : "
                            + d.duree + " mois\n\nConfirmes-tu le dépôt ?")
                    .replyMarkup(kb)
                    .build());
        } else {
            send(chatId, "Utilise les boutons Confirmer ou Annuler.");
        }
    }

    private void handleCallback(CallbackQuery cb) throws TelegramApiException {
        telegramClient.execute(AnswerCallbackQuery.builder().callbackQueryId(cb.getId()).build());
        String chatId = cb.getMessage().getChatId().toString();
        Draft d = drafts.remove(chatId);
        if (d == null || d.step != 2) {
            if (d != null) {
                drafts.put(chatId, d);
            }
            send(chatId, "Aucune demande à confirmer. Tape /credit pour commencer.");
            return;
        }
        if (!"confirm".equals(cb.getData())) {
            send(chatId, "Demande annulée. Rien n'a été envoyé.");
            return;
        }
        try {
            send(chatId, deposerViaMcp(chatId, d.montant, d.duree));
        } catch (Exception e) {
            logger.error("Dépôt MCP échoué pour le chat {}", chatId, e);
            String msg = String.valueOf(e.getMessage());
            if (msg.contains("403")) {
                send(chatId, "Ce compte Telegram n'est pas associé. Génère un code dans Angular, puis envoie /lier CODE.");
            } else {
                send(chatId, "Le service de crédit est indisponible. Ta demande n'a PAS été enregistrée. Réessaie plus tard avec /credit.");
            }
        }
    }

    private void statut(String chatId) throws TelegramApiException {
        try {
            send(chatId, statutViaMcp(chatId));
        } catch (Exception e) {
            logger.error("Consultation MCP echouee pour le chat {}", chatId, e);
            String msg = String.valueOf(e.getMessage());
            if (msg.contains("403")) {
                send(chatId, "Ce compte Telegram n'est pas associé. Génère un code dans Angular, puis envoie /lier CODE.");
            } else {
                send(chatId, "Le service de crédit est indisponible. Réessaie plus tard avec /statut.");
            }
        }
    }

    private String statutViaMcp(String chatId) {
        ToolCallback cb = Arrays.stream(tools.getToolCallbacks())
                .filter(t -> t.getToolDefinition().name().toLowerCase().replace("_", "").contains("consultermesdemandes"))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Outil MCP consulterMesDemandes introuvable"));
        String r = texte(cb.call("{\"chatId\":\"" + chatId + "\"}"));
        if (r.startsWith("\"") && r.endsWith("\"") && r.length() > 1) {
            r = r.substring(1, r.length() - 1);
        }
        return "Tes demandes :\n" + r.replace("\\n", "\n");
    }

    private String deposerViaMcp(String chatId, double montant, int duree) {
        ToolCallback cb = Arrays.stream(tools.getToolCallbacks())
                .filter(t -> t.getToolDefinition().name().toLowerCase().replace("_", "").contains("deposerdemandecredit"))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Outil MCP deposerDemandeCredit introuvable"));
        String input = "{\"chatId\":\"" + chatId + "\",\"montant\":" + montant + ",\"dureeMois\":" + duree + "}";
        return texte(cb.call(input));
    }

    private String texte(String raw) {
        try {
            com.fasterxml.jackson.databind.ObjectMapper m = new com.fasterxml.jackson.databind.ObjectMapper();
            com.fasterxml.jackson.databind.JsonNode n = m.readTree(raw);
            String t = raw;
            if (n.isArray() && n.size() > 0 && n.get(0).has("text")) {
                t = n.get(0).get("text").asText();
            } else if (n.isTextual()) {
                return n.asText();
            }
            try {
                com.fasterxml.jackson.databind.JsonNode in = m.readTree(t);
                if (in.isTextual()) {
                    return in.asText();
                }
            } catch (Exception ignore) { }
            return t;
        } catch (Exception e) {
            return raw;
        }
    }

    private Double nombre(String s) {
        try {
            return Double.parseDouble(s.replace(",", ".").replaceAll("[^0-9.]", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void send(String chatId, String text) throws TelegramApiException {
        telegramClient.execute(new SendMessage(chatId, text));
    }

    private void sendInChunks(String chatId, String text) throws TelegramApiException {
        for (int start = 0; start < text.length(); start += TELEGRAM_MESSAGE_LIMIT) {
            int end = Math.min(start + TELEGRAM_MESSAGE_LIMIT, text.length());
            send(chatId, text.substring(start, end));
        }
    }

    @PreDestroy
    void stop() throws Exception {
        if (botsApplication != null) {
            botsApplication.close();
        }
    }
}