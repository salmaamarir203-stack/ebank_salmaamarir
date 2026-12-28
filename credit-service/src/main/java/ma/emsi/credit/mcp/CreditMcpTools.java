package ma.emsi.credit.mcp;

import lombok.RequiredArgsConstructor;
import ma.emsi.credit.dto.DepotRequest;
import ma.emsi.credit.entity.Canal;
import ma.emsi.credit.entity.DemandeCredit;
import ma.emsi.credit.service.CreditService;
import ma.emsi.credit.service.TelegramLinkService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class CreditMcpTools {

    private final TelegramLinkService links;
    private final CreditService credits;

    @Tool(description = "Depose une demande de credit pour le client lie a un chat Telegram. A appeler UNIQUEMENT apres la confirmation explicite du client.")
    public String deposerDemandeCredit(
            @ToolParam(description = "Identifiant du chat Telegram") String chatId,
            @ToolParam(description = "Montant du credit en MAD") double montant,
            @ToolParam(description = "Duree du credit en mois") int dureeMois) {
        if (montant < 1 || dureeMois < 1) {
            throw new IllegalArgumentException("Montant et duree invalides");
        }
        DepotRequest req = new DepotRequest();
        req.setMontant(montant);
        req.setDureeMois(dureeMois);
        req.setCanal(Canal.TELEGRAM);
        DemandeCredit d = credits.deposer(req, links.customerDe(chatId));
        return "Demande enregistr\u00e9e. R\u00e9f\u00e9rence : " + d.getReference() + ", statut : " + d.getStatut();
    }

    @Tool(description = "Consulte le statut des demandes de credit du client lie a un chat Telegram.")
    public String consulterMesDemandes(
            @ToolParam(description = "Identifiant du chat Telegram") String chatId) {
        List<DemandeCredit> demandes = credits.mesDemandes(links.customerDe(chatId));
        if (demandes.isEmpty()) {
            return "Aucune demande.";
        }
        StringBuilder sb = new StringBuilder();
        for (DemandeCredit d : demandes) {
            sb.append(d.getReference()).append(" | ").append(d.getMontant()).append(" MAD | ")
              .append(d.getDureeMois()).append(" mois | ").append(d.getStatut());
            if (d.getMotifDecision() != null && !d.getMotifDecision().isBlank()) {
                sb.append(" | motif : ").append(d.getMotifDecision());
            }
            sb.append("\n");
        }
        return sb.toString();
    }
}
