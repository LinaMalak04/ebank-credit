package ma.enset.credit.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** Lien entre une conversation Telegram et l'identité E-Bank vérifiée. */
@Entity
public class CompteTelegram {
    @Id
    private Long chatId;
    private String clientId;
    private String clientNom;

    protected CompteTelegram() {
    }

    public CompteTelegram(Long chatId, String clientId, String clientNom) {
        this.chatId = chatId;
        this.clientId = clientId;
        this.clientNom = clientNom;
    }

    public Long getChatId() { return chatId; }
    public String getClientId() { return clientId; }
    public String getClientNom() { return clientNom; }
}
