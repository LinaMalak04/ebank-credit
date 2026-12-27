package ma.enset.credit.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ma.enset.credit.entities.Canal;
import ma.enset.credit.entities.DemandeCredit;
import ma.enset.credit.services.CreditService;
import ma.enset.credit.services.TelegramService;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Le code est demandé par le client depuis Angular ; le reste est réservé au serveur MCP (rôle BOT).
 * Le bot envoie un chatId, jamais une identité client : c'est ce service qui retrouve le client.
 */
@RestController
@RequestMapping("/api/telegram")
public class TelegramController {
    private final TelegramService telegram;
    private final CreditService credits;

    public TelegramController(TelegramService telegram, CreditService credits) {
        this.telegram = telegram;
        this.credits = credits;
    }

    public record CodeResponse(String code, Instant expireLe) {
    }

    public record AssociationRequest(@NotBlank String code, @NotNull Long chatId) {
    }

    public record AssociationResponse(String clientNom) {
    }

    public record DepotTelegramRequest(@NotNull Long chatId, @NotNull BigDecimal montant, @NotNull Integer dureeMois) {
    }

    @PostMapping("/code")
    @ResponseStatus(HttpStatus.CREATED)
    public CodeResponse creerCode(JwtAuthenticationToken auth) {
        var code = telegram.creerCode(auth.getToken().getSubject(), CreditController.nom(auth));
        return new CodeResponse(code.getCode(), code.getExpireLe());
    }

    @PostMapping("/associations")
    public AssociationResponse associer(@Valid @RequestBody AssociationRequest r) {
        return new AssociationResponse(telegram.associer(r.code(), r.chatId()).getClientNom());
    }

    @PostMapping("/credits")
    @ResponseStatus(HttpStatus.CREATED)
    public DemandeCredit deposer(@Valid @RequestBody DepotTelegramRequest r) {
        var compte = telegram.compte(r.chatId());
        return credits.deposer(compte.getClientId(), compte.getClientNom(), r.montant(), r.dureeMois(), Canal.TELEGRAM);
    }

    @GetMapping("/credits")
    public List<DemandeCredit> demandes(@RequestParam Long chatId) {
        return credits.demandesDuClient(telegram.compte(chatId).getClientId());
    }
}
