package ma.enset.credit.events;

import ma.enset.credit.entities.Canal;
import ma.enset.credit.entities.DemandeCredit;
import ma.enset.credit.entities.StatutDemande;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Message publié dans Kafka. eventId permet aux consommateurs d'ignorer les doublons. */
public record CreditEvent(String eventId, Type type, String reference, String clientId, BigDecimal montant,
                          int dureeMois, Canal canal, StatutDemande statut, String motif,
                          Instant dateDepot, Instant dateDecision) {

    public enum Type { DEMANDE_CREEE, DEMANDE_TRAITEE }

    public static CreditEvent de(Type type, DemandeCredit d) {
        return new CreditEvent(UUID.randomUUID().toString(), type, d.getReference(), d.getClientId(), d.getMontant(),
                d.getDureeMois(), d.getCanal(), d.getStatut(), d.getMotif(), d.getDateDepot(), d.getDateDecision());
    }
}
