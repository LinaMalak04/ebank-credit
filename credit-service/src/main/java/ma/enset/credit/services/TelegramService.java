package ma.enset.credit.services;

import ma.enset.credit.entities.CodeAssociation;
import ma.enset.credit.entities.CompteTelegram;
import ma.enset.credit.repositories.CodeAssociationRepository;
import ma.enset.credit.repositories.CompteTelegramRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.NoSuchElementException;

@Service
@Transactional
public class TelegramService {
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final Duration VALIDITE = Duration.ofMinutes(10);

    private final CodeAssociationRepository codes;
    private final CompteTelegramRepository comptes;
    private final SecureRandom hasard = new SecureRandom();

    public TelegramService(CodeAssociationRepository codes, CompteTelegramRepository comptes) {
        this.codes = codes;
        this.comptes = comptes;
    }

    /** Un nouveau code annule le précédent du même client. */
    public CodeAssociation creerCode(String clientId, String clientNom) {
        codes.deleteByClientId(clientId);
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            code.append(ALPHABET.charAt(hasard.nextInt(ALPHABET.length())));
        }
        return codes.save(new CodeAssociation(code.toString(), clientId, clientNom, Instant.now().plus(VALIDITE)));
    }

    public CompteTelegram associer(String code, Long chatId) {
        CodeAssociation association = codes.findByCode(code.trim().toUpperCase())
                .filter(c -> c.getExpireLe().isAfter(Instant.now()))
                .orElseThrow(() -> new IllegalArgumentException("Code invalide ou expiré"));
        codes.delete(association);
        return comptes.save(new CompteTelegram(chatId, association.getClientId(), association.getClientNom()));
    }

    @Transactional(readOnly = true)
    public CompteTelegram compte(Long chatId) {
        return comptes.findById(chatId)
                .orElseThrow(() -> new NoSuchElementException("Ce compte Telegram n'est associé à aucun client E-Bank"));
    }
}
