package ma.emsi.credit.repository;

import ma.emsi.credit.entity.DemandeCredit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DemandeCreditRepository extends JpaRepository<DemandeCredit, Long> {
    List<DemandeCredit> findByCustomerIdOrderByDateDepotDesc(String customerId);
    Optional<DemandeCredit> findByReference(String reference);
}