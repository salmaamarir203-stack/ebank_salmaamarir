package ma.emsi.releves;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReleveRepository extends JpaRepository<Releve, Long> {
    boolean existsByAccountIdAndMois(String accountId, String mois);
    List<Releve> findByCustomerIdOrderByMoisDesc(Long customerId);
}
