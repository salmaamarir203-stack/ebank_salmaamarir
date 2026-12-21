package ma.emsi.credit.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class DemandeCredit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String reference;

    // Identité vérifiée du client (plus tard : le "sub" du token Keycloak)
    private String customerId;

    private double montant;
    private int dureeMois;

    @Enumerated(EnumType.STRING)
    private Canal canal;

    @Enumerated(EnumType.STRING)
    private StatutCredit statut;

    private String motifDecision;
    private String conseillerId;

    private LocalDateTime dateDepot;
    private LocalDateTime dateDecision;
}