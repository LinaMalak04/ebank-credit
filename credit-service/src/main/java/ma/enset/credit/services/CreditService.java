package ma.enset.credit.services;

import ma.enset.credit.entities.Canal;
import ma.enset.credit.entities.DemandeCredit;
import ma.enset.credit.entities.StatutDemande;
import ma.enset.credit.events.CreditEvent;
import ma.enset.credit.repositories.DemandeCreditRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Year;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
@Transactional
public class CreditService {
    static final ZoneId ZONE = ZoneId.of("Africa/Casablanca");
    static final BigDecimal MONTANT_MIN = new BigDecimal("1000");
    static final BigDecimal MONTANT_MAX = new BigDecimal("1000000");
    static final int DUREE_MIN = 6;
    static final int DUREE_MAX = 300;

    private final DemandeCreditRepository demandes;
    private final ApplicationEventPublisher evenements;

    public CreditService(DemandeCreditRepository demandes, ApplicationEventPublisher evenements) {
        this.demandes = demandes;
        this.evenements = evenements;
    }

    /** Point d'entrée unique des deux canaux : les règles sont donc les mêmes partout. */
    public DemandeCredit deposer(String clientId, String clientNom, BigDecimal montant, Integer dureeMois, Canal canal) {
        if (montant == null || montant.compareTo(MONTANT_MIN) < 0 || montant.compareTo(MONTANT_MAX) > 0
                || montant.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Le montant doit être compris entre 1000 et 1000000, avec 2 décimales au maximum");
        }
        if (dureeMois == null || dureeMois < DUREE_MIN || dureeMois > DUREE_MAX) {
            throw new IllegalArgumentException("La durée doit être comprise entre 6 et 300 mois");
        }
        DemandeCredit demande = demandes.save(new DemandeCredit(nouvelleReference(), clientId, clientNom,
                montant, dureeMois, canal, maintenant()));
        evenements.publishEvent(CreditEvent.de(CreditEvent.Type.DEMANDE_CREEE, demande));
        return demande;
    }

    public DemandeCredit decider(String reference, StatutDemande decision, String motif, String conseiller) {
        DemandeCredit demande = consulter(reference);
        demande.decider(decision, motif, conseiller, maintenant());
        demandes.flush();
        evenements.publishEvent(CreditEvent.de(CreditEvent.Type.DEMANDE_TRAITEE, demande));
        return demande;
    }

    @Transactional(readOnly = true)
    public DemandeCredit consulter(String reference) {
        return demandes.findById(reference)
                .orElseThrow(() -> new NoSuchElementException("Demande " + reference + " introuvable"));
    }

    @Transactional(readOnly = true)
    public List<DemandeCredit> demandesDuClient(String clientId) {
        return demandes.findByClientIdOrderByDateDepotDesc(clientId);
    }

    /** Dates incluses ; une date absente signifie "sans limite". */
    @Transactional(readOnly = true)
    public List<DemandeCredit> demandesDeposees(LocalDate du, LocalDate au) {
        if (du != null && au != null && du.isAfter(au)) {
            throw new IllegalArgumentException("La date de début doit précéder la date de fin");
        }
        LocalDate debut = du != null ? du : LocalDate.of(2000, 1, 1);
        LocalDate fin = au != null ? au.plusDays(1) : LocalDate.of(3000, 1, 1);
        return demandes.findByDateDepotGreaterThanEqualAndDateDepotLessThanOrderByDateDepotDesc(
                debut.atStartOfDay(ZONE).toInstant(), fin.atStartOfDay(ZONE).toInstant());
    }

    @Transactional(readOnly = true)
    public Statistiques statistiques(LocalDate du, LocalDate au) {
        List<DemandeCredit> liste = demandesDeposees(du, au);
        var delai = liste.stream().filter(d -> d.getDateDecision() != null)
                .mapToLong(d -> Duration.between(d.getDateDepot(), d.getDateDecision()).toSeconds()).average();
        return new Statistiques(compter(liste, StatutDemande.EN_ATTENTE), compter(liste, StatutDemande.ACCEPTEE),
                compter(liste, StatutDemande.REFUSEE), delai.isPresent() ? delai.getAsDouble() : null);
    }

    /** delaiMoyenSecondes vaut null tant qu'aucune demande de la période n'est traitée. */
    public record Statistiques(long enAttente, long acceptees, long refusees, Double delaiMoyenSecondes) {
    }

    private static long compter(List<DemandeCredit> liste, StatutDemande statut) {
        return liste.stream().filter(d -> d.getStatut() == statut).count();
    }

    private static Instant maintenant() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }

    private static String nouvelleReference() {
        return "CR-" + Year.now(ZONE) + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
