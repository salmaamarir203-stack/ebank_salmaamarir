package ma.emsi.credit.web;

import lombok.RequiredArgsConstructor;
import ma.emsi.credit.dto.DepotRequest;
import ma.emsi.credit.entity.Canal;
import ma.emsi.credit.entity.DemandeCredit;
import ma.emsi.credit.service.CreditService;
import ma.emsi.credit.service.TelegramLinkService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class TelegramController {

    private final TelegramLinkService links;
    private final CreditService credits;

    @Value("${credit.internal-key}")
    private String internalKey;

    public record LinkRequest(String code, String chatId) {}
    public record DepotTelegram(String chatId, double montant, int dureeMois) {}

    private void verifier(String key) {
        if (key == null || !key.equals(internalKey)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clé interne invalide");
        }
    }

    // Angular (client connecté) : obtenir un code à envoyer au bot
    @PostMapping("/api/telegram/link-code")
    public Map<String, String> code(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("code", links.genererCode(jwt.getSubject()), "validite", "10 minutes");
    }

    // Bot : lier le chat Telegram avec le code
    @PostMapping("/internal/telegram/link")
    public Map<String, String> lier(@RequestHeader(value = "X-Internal-Key", required = false) String key,
                                    @RequestBody LinkRequest req) {
        verifier(key);
        links.lier(req.code(), req.chatId());
        return Map.of("statut", "LIE");
    }

    // Outil MCP : déposer pour le client lié à ce chat
    @PostMapping("/internal/credits")
    @ResponseStatus(HttpStatus.CREATED)
    public DemandeCredit deposer(@RequestHeader(value = "X-Internal-Key", required = false) String key,
                                 @RequestBody DepotTelegram req) {
        verifier(key);
        if (req.montant() < 1 || req.dureeMois() < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Montant et durée invalides");
        }
        String customerId = links.customerDe(req.chatId());
        DepotRequest d = new DepotRequest();
        d.setMontant(req.montant());
        d.setDureeMois(req.dureeMois());
        d.setCanal(Canal.TELEGRAM);
        return credits.deposer(d, customerId);
    }

    // Outil MCP (extension) : suivre ses demandes
    @GetMapping("/internal/credits/mine")
    public List<DemandeCredit> mes(@RequestHeader(value = "X-Internal-Key", required = false) String key,
                                   @RequestParam("chatId") String chatId) {
        verifier(key);
        return credits.mesDemandes(links.customerDe(chatId));
    }
}