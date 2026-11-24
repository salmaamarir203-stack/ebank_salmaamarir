package com.ma.ebankbot.telegram;

import com.ma.ebankbot.agent.EbankAiAgent;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.send.SendChatAction;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

@Service
public class TelegramBotService implements LongPollingSingleThreadUpdateConsumer {

    private static final Logger logger = LoggerFactory.getLogger(TelegramBotService.class);
    private static final int TELEGRAM_MESSAGE_LIMIT = 4096;

    private final EbankAiAgent agent;
    private final String token;
    private TelegramBotsLongPollingApplication botsApplication;
    private TelegramClient telegramClient;

    public TelegramBotService(EbankAiAgent agent,
                              @Value("${telegram.bot.token:}") String token) {
        this.agent = agent;
        this.token = token;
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
            // On ne relance PAS l'exception : Telegram est facultatif,
            // il ne doit pas empêcher le reste de l'application de démarrer.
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
        if (!update.hasMessage() || !update.getMessage().hasText()) {
            return;
        }

        String chatId = update.getMessage().getChatId().toString();
        String question = update.getMessage().getText().trim();
        if (question.isEmpty()) {
            return;
        }

        try {
            telegramClient.execute(new SendChatAction(chatId, "typing"));
            String answer = agent.chat(question, "telegram-" + chatId);
            sendInChunks(chatId, answer == null || answer.isBlank() ? "Je ne sais pas." : answer);
        } catch (TelegramApiException e) {
            logger.error("Failed to reply to Telegram chat {}", chatId, e);
        } catch (RuntimeException e) {
            logger.error("Chatbot request failed for Telegram chat {}", chatId, e);
            try {
                telegramClient.execute(new SendMessage(chatId, "Désolé, le chatbot est temporairement indisponible."));
            } catch (TelegramApiException sendError) {
                logger.error("Failed to send Telegram error response to chat {}", chatId, sendError);
            }
        }
    }

    private void sendInChunks(String chatId, String text) throws TelegramApiException {
        for (int start = 0; start < text.length(); start += TELEGRAM_MESSAGE_LIMIT) {
            int end = Math.min(start + TELEGRAM_MESSAGE_LIMIT, text.length());
            telegramClient.execute(new SendMessage(chatId, text.substring(start, end)));
        }
    }

    @PreDestroy
    void stop() throws Exception {
        if (botsApplication != null) {
            botsApplication.close();
        }
    }
}