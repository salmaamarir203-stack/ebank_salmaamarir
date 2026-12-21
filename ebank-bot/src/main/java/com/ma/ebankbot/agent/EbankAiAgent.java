package com.ma.ebankbot.agent;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

@Service
public class EbankAiAgent {

    private final ChatClient chatClient;

    public EbankAiAgent(ChatClient.Builder chatClient,
                        ToolCallbackProvider tools,
                        ChatMemory chatMemory) {
        this.chatClient = chatClient
                .defaultSystem("""
                        Tu es un assistant bancaire qui répond aux questions de l'utilisateur
                        uniquement à propos des clients et des comptes bancaires,
                        en utilisant les outils mis à ta disposition.
                        Si l'utilisateur te salue ou présente une formule de politesse,
                        réponds brièvement et propose ton aide pour les clients ou les comptes bancaires.
                        Présente les listes sous forme de tableau Markdown lisible quand cela convient.
                        Si la question n'a aucun rapport avec les clients ou les comptes bancaires,
                        ou si aucune information n'est disponible, réponds exactement : je ne sais pas.
                        """)
                .defaultToolCallbacks(java.util.Arrays.stream(tools.getToolCallbacks()).filter(t -> !t.getToolDefinition().name().toLowerCase().replace("_", "").matches(".*(deposerdemandecredit|consultermesdemandes).*")).toArray(org.springframework.ai.tool.ToolCallback[]::new))
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
    }

    public String chat(String query) {
        return chat(query, "C1");
    }

    public String chat(String query, String conversationId) {
        return chatClient.prompt(query)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                .call()
                .content();
    }

    public Flux<String> chatStream(String query) {
        return chatStream(query, "C1");
    }

    public Flux<String> chatStream(String query, String conversationId) {
        return chatClient.prompt(query)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                .stream()
                .content();
    }
}