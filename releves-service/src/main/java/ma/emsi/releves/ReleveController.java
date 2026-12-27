package ma.emsi.releves;

import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/releves")
public class ReleveController {
    private final ReleveRepository repository;
    private final ReleveJobService jobs;
    private final Environment env;

    public ReleveController(ReleveRepository repository, ReleveJobService jobs, Environment env) {
        this.repository = repository;
        this.jobs = jobs;
        this.env = env;
    }

    private Long client(Jwt jwt) {
        Long id = env.getProperty("releves.clients." + jwt.getClaimAsString("preferred_username"), Long.class);
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Aucun client E-Bank associe");
        }
        return id;
    }

    @PostMapping("/generer")
    public Map<String, Object> generer(@RequestParam("mois") String mois) throws Exception {
        long avant = repository.count();
        String statut = jobs.lancer(mois);
        return Map.of("statut", statut, "nouveaux", repository.count() - avant, "total", repository.count());
    }

    @GetMapping("/mine")
    public List<Releve> mine(@AuthenticationPrincipal Jwt jwt) {
        return repository.findByCustomerIdOrderByMoisDesc(client(jwt));
    }

    @GetMapping("/{id}/csv")
    public ResponseEntity<String> csv(@PathVariable("id") Long id, @AuthenticationPrincipal Jwt jwt) {
        Releve r = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!r.getCustomerId().equals(client(jwt))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        StringBuilder s = new StringBuilder("Compte;" + r.getAccountId() + "\nMois;" + r.getMois()
                + "\nSolde ouverture;" + r.getSoldeOuverture() + "\nTotal debits;" + r.getTotalDebit()
                + "\nTotal credits;" + r.getTotalCredit() + "\nSolde cloture;" + r.getSoldeCloture()
                + "\n\nDate;Type;Montant;Solde\n");
        r.getLignes().forEach(l -> s.append(l.dateOperation()).append(';').append(l.typeOperation())
                .append(';').append(l.montant()).append(';').append(l.soldeApres()).append('\n'));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8")
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=releve-" + r.getMois() + ".csv")
                .body(s.toString());
    }
}
