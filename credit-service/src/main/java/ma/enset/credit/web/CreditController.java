package ma.enset.credit.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.enset.credit.entities.Canal;
import ma.enset.credit.entities.DemandeCredit;
import ma.enset.credit.entities.StatutDemande;
import ma.enset.credit.services.CreditService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/credits")
public class CreditController {
    private final CreditService service;

    public CreditController(CreditService service) {
        this.service = service;
    }

    public record DepotRequest(@NotNull BigDecimal montant, @NotNull Integer dureeMois) {
    }

    public record DecisionRequest(@NotNull StatutDemande decision, @NotBlank @Size(max = 255) String motif) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DemandeCredit deposer(@Valid @RequestBody DepotRequest r, JwtAuthenticationToken auth) {
        return service.deposer(auth.getToken().getSubject(), nom(auth), r.montant(), r.dureeMois(), Canal.ANGULAR);
    }

    @GetMapping("/mes-demandes")
    public List<DemandeCredit> mesDemandes(JwtAuthenticationToken auth) {
        return service.demandesDuClient(auth.getToken().getSubject());
    }

    @GetMapping("/{reference}")
    public DemandeCredit consulter(@PathVariable String reference, JwtAuthenticationToken auth) {
        DemandeCredit demande = service.consulter(reference);
        boolean conseiller = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_CONSEILLER"));
        if (!conseiller && !demande.getClientId().equals(auth.getToken().getSubject())) {
            throw new AccessDeniedException("Cette demande appartient à un autre client");
        }
        return demande;
    }

    @GetMapping
    public List<DemandeCredit> toutes(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au) {
        return service.demandesDeposees(du, au);
    }

    @GetMapping("/stats")
    public CreditService.Statistiques statistiques(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au) {
        return service.statistiques(du, au);
    }

    @PutMapping("/{reference}/decision")
    public DemandeCredit decider(@PathVariable String reference, @Valid @RequestBody DecisionRequest r,
                                 JwtAuthenticationToken auth) {
        return service.decider(reference, r.decision(), r.motif(), nom(auth));
    }

    static String nom(JwtAuthenticationToken auth) {
        return auth.getToken().getClaimAsString("preferred_username");
    }
}
