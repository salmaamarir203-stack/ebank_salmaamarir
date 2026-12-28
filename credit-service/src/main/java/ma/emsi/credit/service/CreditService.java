package ma.emsi.credit.service;

import lombok.RequiredArgsConstructor;
import ma.emsi.credit.dto.DepotRequest;
import ma.emsi.credit.entity.DemandeCredit;
import ma.emsi.credit.entity.StatutCredit;
import ma.emsi.credit.repository.DemandeCreditRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CreditService {

    private final DemandeCreditRepository repository;
    private final CreditEventPublisher publisher;

    public DemandeCredit deposer(DepotRequest req, String customerId) {
        DemandeCredit d = DemandeCredit.builder()
                .reference("CR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .customerId(customerId)
                .montant(req.getMontant())
                .dureeMois(req.getDureeMois())
                .canal(req.getCanal())
                .statut(StatutCredit.EN_ATTENTE)
                .dateDepot(LocalDateTime.now())
                .build();
        DemandeCredit saved = repository.save(d);
        publisher.publier(saved);
        return saved;
    }

    public List<DemandeCredit> mesDemandes(String customerId) {
        return repository.findByCustomerIdOrderByDateDepotDesc(customerId);
    }

    public List<DemandeCredit> toutes() {
        return repository.findAll();
    }

    public DemandeCredit trouver(String reference) {
        return repository.findByReference(reference)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Demande introuvable"));
    }

    public DemandeCredit decider(String reference, boolean accepter, String motif, String conseillerId) {
        DemandeCredit d = trouver(reference);

        if (d.getStatut() != StatutCredit.EN_ATTENTE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Demande déjà traitée");
        }
        if (!accepter && (motif == null || motif.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le motif est obligatoire pour un refus");
        }

        d.setStatut(accepter ? StatutCredit.ACCEPTEE : StatutCredit.REFUSEE);
        d.setMotifDecision(motif);
        d.setConseillerId(conseillerId);
        d.setDateDecision(LocalDateTime.now());
        DemandeCredit saved = repository.save(d);
        publisher.publier(saved);
        return saved;
    }
}