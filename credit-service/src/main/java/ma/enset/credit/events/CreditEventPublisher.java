package ma.enset.credit.events;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.admin.NewTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class CreditEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(CreditEventPublisher.class);

    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper json;
    private final String topic;

    public CreditEventPublisher(KafkaTemplate<String, String> kafka, ObjectMapper json,
                                @Value("${app.kafka.topic}") String topic) {
        this.kafka = kafka;
        this.json = json;
        this.topic = topic;
    }

    /**
     * Appelé seulement après l'enregistrement en base (AFTER_COMMIT).
     * La clé est la référence : les événements d'une même demande restent dans l'ordre.
     * Limite connue : si Kafka est arrêté à ce moment, l'événement est perdu et l'erreur est journalisée.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publier(CreditEvent event) {
        try {
            kafka.send(topic, event.reference(), json.writeValueAsString(event)).whenComplete((ok, erreur) -> {
                if (erreur != null) {
                    log.error("Événement {} non publié ({})", event.eventId(), event.reference(), erreur);
                } else {
                    log.info("Événement {} {} publié pour {}", event.type(), event.eventId(), event.reference());
                }
            });
        } catch (JsonProcessingException | KafkaException e) {
            log.error("Événement {} non publié ({})", event.eventId(), event.reference(), e);
        }
    }

    @org.springframework.context.annotation.Configuration
    static class TopicConfig {
        @Bean
        NewTopic creditEventsTopic(@Value("${app.kafka.topic}") String topic) {
            return TopicBuilder.name(topic).partitions(3).replicas(1).build();
        }
    }
}
