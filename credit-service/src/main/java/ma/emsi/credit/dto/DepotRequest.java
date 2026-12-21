package ma.emsi.credit.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;
import ma.emsi.credit.entity.Canal;

@Data
public class DepotRequest {
    @Min(1)
    private double montant;
    @Min(1)
    private int dureeMois;
    private Canal canal = Canal.ANGULAR;
    // Temporaire : sera remplacé par l'identité du token à l'étape Keycloak
    private String customerId;
}