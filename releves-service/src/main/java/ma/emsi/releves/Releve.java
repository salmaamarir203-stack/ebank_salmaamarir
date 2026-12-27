package ma.emsi.releves;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"accountId", "mois"}))
@Getter @Setter @NoArgsConstructor
public class Releve {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String accountId;
    private Long customerId;
    private String mois; // AAAA-MM
    private double soldeOuverture;
    private double soldeCloture;
    private double totalDebit;
    private double totalCredit;

    @ElementCollection(fetch = FetchType.EAGER)
    @OrderColumn
    private java.util.List<Ligne> lignes = new java.util.ArrayList<>();

    @Embeddable
    public record Ligne(String dateOperation, String typeOperation, double montant, double soldeApres) {}
}
