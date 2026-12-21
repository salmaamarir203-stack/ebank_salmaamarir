package ma.emsi.credit.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import ma.emsi.credit.dto.DecisionRequest;
import ma.emsi.credit.dto.DepotRequest;
import ma.emsi.credit.entity.DemandeCredit;
import ma.emsi.credit.service.CreditService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/credits")
@RequiredArgsConstructor
public class CreditController {

    private final CreditService service;

    // Client : dépôt (identité = sub du token)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DemandeCredit deposer(@Valid @RequestBody DepotRequest req,
                                 @AuthenticationPrincipal Jwt jwt) {
        return service.deposer(req, jwt.getSubject());
    }

    // Client : ses propres demandes
    @GetMapping("/mine")
    public List<DemandeCredit> mesDemandes(@AuthenticationPrincipal Jwt jwt) {
        return service.mesDemandes(jwt.getSubject());
    }

    // Conseiller : toutes les demandes
    @GetMapping
    public List<DemandeCredit> toutes() {
        return service.toutes();
    }

    // Client : seulement la sienne. Conseiller : toutes.
    @GetMapping("/{reference}")
    public DemandeCredit une(@PathVariable("reference") String reference,
                             @AuthenticationPrincipal Jwt jwt,
                             Authentication auth) {
        DemandeCredit d = service.trouver(reference);
        boolean conseiller = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_CONSEILLER"));
        if (!conseiller && !jwt.getSubject().equals(d.getCustomerId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès interdit");
        }
        return d;
    }

    // Conseiller : accepter
    @PutMapping("/{reference}/accept")
    public DemandeCredit accepter(@PathVariable("reference") String reference,
                                  @RequestBody(required = false) DecisionRequest body,
                                  @AuthenticationPrincipal Jwt jwt) {
        return service.decider(reference, true,
                body == null ? null : body.getMotif(),
                jwt.getClaimAsString("preferred_username"));
    }

    // Conseiller : refuser (motif obligatoire)
    @PutMapping("/{reference}/reject")
    public DemandeCredit refuser(@PathVariable("reference") String reference,
                                 @RequestBody DecisionRequest body,
                                 @AuthenticationPrincipal Jwt jwt) {
        return service.decider(reference, false, body.getMotif(),
                jwt.getClaimAsString("preferred_username"));
    }
}