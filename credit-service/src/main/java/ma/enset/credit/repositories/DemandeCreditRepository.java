package ma.enset.credit.repositories;

import ma.enset.credit.entities.DemandeCredit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface DemandeCreditRepository extends JpaRepository<DemandeCredit, String> {
    List<DemandeCredit> findByClientIdOrderByDateDepotDesc(String clientId);

    List<DemandeCredit> findByDateDepotGreaterThanEqualAndDateDepotLessThanOrderByDateDepotDesc(Instant debut, Instant fin);
}
