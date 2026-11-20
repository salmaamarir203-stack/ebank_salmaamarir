package com.ma.ebankbot.discord;

import com.ma.ebankbot.agent.EbankAiAgent;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.requests.GatewayIntent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class DiscordBotService extends ListenerAdapter {

    private static final Logger logger = LoggerFactory.getLogger(DiscordBotService.class);
    private final EbankAiAgent agent;
    private final String token;
    private JDA jda;

    public DiscordBotService(EbankAiAgent agent,
                             @Value("${discord.token:}") String token) {
        this.agent = agent;
        this.token = token;
    }

    @PostConstruct
    void start() {
        if (token == null || token.isBlank()) {
            return;
        }

        try {
            jda = JDABuilder.createLight(token, GatewayIntent.GUILD_MESSAGES, GatewayIntent.MESSAGE_CONTENT)
                    .addEventListeners(this)
                    .build()
                    .awaitReady();
            logger.info("Discord bot connected as {}", jda.getSelfUser().getName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while connecting Discord bot", e);
        }
    }

    @Override
    public void onMessageReceived(MessageReceivedEvent event) {
        if (event.getAuthor().isBot()) {
            return;
        }

        String question = event.getMessage().getContentRaw().trim();
        if (question.isEmpty()) {
            return;
        }

        event.getChannel().sendTyping().queue();
        try {
            String answer = agent.chat(question, "discord-" + event.getChannel().getId());
            if (answer.length() > 2000) {
                answer = answer.substring(0, 2000);
            }
            event.getChannel().sendMessage(answer).queue();
        } catch (RuntimeException e) {
            logger.error("Chatbot request failed for Discord channel {}", event.getChannel().getId(), e);
            event.getChannel().sendMessage("Désolé, le chatbot est temporairement indisponible.").queue();
        }
    }

    @PreDestroy
    void stop() {
        if (jda != null) {
            jda.shutdownNow();
        }
    }
}
