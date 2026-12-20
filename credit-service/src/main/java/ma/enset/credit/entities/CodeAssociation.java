package ma.enset.credit.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

import java.time.Instant;

/** Code temporaire, à usage unique, créé depuis une session Angular authentifiée. */
@Entity
public class CodeAssociation {
    @Id
    private String code;
    private String clientId;
    private String clientNom;
    private Instant expireLe;

    protected CodeAssociation() {
    }

    public CodeAssociation(String code, String clientId, String clientNom, Instant expireLe) {
        this.code = code;
        this.clientId = clientId;
        this.clientNom = clientNom;
        this.expireLe = expireLe;
    }

    public String getCode() { return code; }
    public String getClientId() { return clientId; }
    public String getClientNom() { return clientNom; }
    public Instant getExpireLe() { return expireLe; }
}
