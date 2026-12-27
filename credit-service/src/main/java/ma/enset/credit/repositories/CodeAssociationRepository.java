package ma.enset.credit.repositories;

import jakarta.persistence.LockModeType;
import ma.enset.credit.entities.CodeAssociation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface CodeAssociationRepository extends JpaRepository<CodeAssociation, String> {
    /** Verrou : un même code ne peut pas être utilisé deux fois en parallèle. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CodeAssociation> findByCode(String code);

    void deleteByClientId(String clientId);
}
