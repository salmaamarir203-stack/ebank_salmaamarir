package ma.emsi.credit.service;

import ma.emsi.credit.entity.DemandeCredit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class CreditEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(CreditEventPublisher.class);
    private final KafkaTemplate<String, String> kafka;

    public CreditEventPublisher(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    // Une panne de Kafka ne doit pas faire echouer la demande
    public void publier(DemandeCredit d) {
        String json = "{\"reference\":\"" + d.getReference() + "\",\"statut\":\"" + d.getStatut()
                + "\",\"montant\":" + d.getMontant() + "}";
        try {
            kafka.send("credit-events", d.getReference(), json);
        } catch (Exception e) {
            log.warn("Evenement credit non publie : {}", e.getMessage());
        }
    }
}
