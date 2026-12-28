package com.ma.analytics;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
public class CreditStats {

    private static final Logger log = LoggerFactory.getLogger(CreditStats.class);
    private final ObjectMapper mapper;
    // dernier etat connu de chaque demande : un evenement recu deux fois n'est pas compte deux fois
    private final Map<String, JsonNode> demandes = new ConcurrentHashMap<>();

    public CreditStats(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @KafkaListener(topics = "credit-events", groupId = "analytics-credits-${random.uuid}")
    public void recevoir(String json) {
        try {
            JsonNode e = mapper.readTree(json);
            demandes.put(e.get("reference").asText(), e);
        } catch (Exception ex) {
            log.warn("Evenement credit ignore : {}", ex.getMessage());
        }
    }

    @GetMapping("/api/analytics/credits")
    public Map<String, Object> credits() {
        return Map.of(
                "total", demandes.size(),
                "enAttente", compter("EN_ATTENTE"),
                "acceptees", compter("ACCEPTEE"),
                "refusees", compter("REFUSEE"),
                "montantTotal", demandes.values().stream().mapToDouble(e -> e.path("montant").asDouble()).sum());
    }

    private long compter(String statut) {
        return demandes.values().stream().filter(e -> statut.equals(e.path("statut").asText())).count();
    }
}
