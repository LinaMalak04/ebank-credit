package ma.enset.credit.entities;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
public class DemandeCredit {
    @Id
    private String reference;
    /** Identifiant Keycloak du client (claim "sub"). */
    @Column(nullable = false)
    private String clientId;
    private String clientNom;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal montant;
    private int dureeMois;
    @Enumerated(EnumType.STRING)
    private Canal canal;
    @Enumerated(EnumType.STRING)
    private StatutDemande statut;
    private String motif;
    private String conseiller;
    @Column(nullable = false)
    private Instant dateDepot;
    private Instant dateDecision;
    /** Empêche deux conseillers de traiter la même demande en même temps. */
    @Version
    private Long version;

    protected DemandeCredit() {
    }

    public DemandeCredit(String reference, String clientId, String clientNom, BigDecimal montant,
                         int dureeMois, Canal canal, Instant dateDepot) {
        this.reference = reference;
        this.clientId = clientId;
        this.clientNom = clientNom;
        this.montant = montant;
        this.dureeMois = dureeMois;
        this.canal = canal;
        this.dateDepot = dateDepot;
        this.statut = StatutDemande.EN_ATTENTE;
    }

    /** Une demande déjà traitée conserve sa décision. */
    public void decider(StatutDemande decision, String motif, String conseiller, Instant date) {
        if (decision == StatutDemande.EN_ATTENTE) {
            throw new IllegalArgumentException("La décision doit être ACCEPTEE ou REFUSEE");
        }
        if (statut != StatutDemande.EN_ATTENTE) {
            throw new IllegalStateException("La demande " + reference + " a déjà été traitée");
        }
        this.statut = decision;
        this.motif = motif;
        this.conseiller = conseiller;
        this.dateDecision = date;
    }

    public String getReference() { return reference; }
    public String getClientId() { return clientId; }
    public String getClientNom() { return clientNom; }
    public BigDecimal getMontant() { return montant; }
    public int getDureeMois() { return dureeMois; }
    public Canal getCanal() { return canal; }
    public StatutDemande getStatut() { return statut; }
    public String getMotif() { return motif; }
    public String getConseiller() { return conseiller; }
    public Instant getDateDepot() { return dateDepot; }
    public Instant getDateDecision() { return dateDecision; }
}
