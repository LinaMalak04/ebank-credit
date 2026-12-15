package ma.enset.credit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.enset.credit.entities.CodeAssociation;
import ma.enset.credit.repositories.*;
import ma.enset.credit.security.RolesKeycloak;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@EmbeddedKafka(topics = "credit-events", partitions = 3)
class CreditApiTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired DemandeCreditRepository demandes;
    @Autowired CodeAssociationRepository codes;
    @Autowired CompteTelegramRepository comptes;
    @Autowired EmbeddedKafkaBroker broker;

    final RequestPostProcessor alice = utilisateur("alice", "CLIENT");
    final RequestPostProcessor bob = utilisateur("bob", "CLIENT");
    final RequestPostProcessor conseiller = utilisateur("sara", "CONSEILLER");
    final RequestPostProcessor bot = utilisateur("mcp", "BOT");
    Consumer<String, String> consommateur;

    static RequestPostProcessor utilisateur(String nom, String role) {
        return jwt().jwt(j -> j.subject("id-" + nom).claim("preferred_username", nom)
                .claim("realm_access", Map.of("roles", List.of(role)))).authorities(new RolesKeycloak());
    }

    @BeforeEach
    void preparer() {
        demandes.deleteAll();
        codes.deleteAll();
        comptes.deleteAll();
        consommateur = new DefaultKafkaConsumerFactory<String, String>(
                KafkaTestUtils.consumerProps(UUID.randomUUID().toString(), "false", broker),
                new org.apache.kafka.common.serialization.StringDeserializer(),
                new org.apache.kafka.common.serialization.StringDeserializer()).createConsumer();
        broker.consumeFromAnEmbeddedTopic(consommateur, "credit-events");
    }

    @AfterEach
    void fermer() {
        consommateur.close();
    }

    MockHttpServletRequestBuilder corps(MockHttpServletRequestBuilder r, String contenu) {
        return r.contentType(MediaType.APPLICATION_JSON).content(contenu);
    }

    String deposer(RequestPostProcessor qui) throws Exception {
        return lire(corps(post("/api/credits"), "{\"montant\":50000,\"dureeMois\":24}").with(qui), 201).get("reference").asText();
    }

    JsonNode lire(MockHttpServletRequestBuilder r, int statut) throws Exception {
        return json.readTree(mvc.perform(r).andExpect(status().is(statut)).andReturn().getResponse().getContentAsByteArray());
    }

    MockHttpServletRequestBuilder decision(String reference, String decision, String motif) {
        return corps(put("/api/credits/" + reference + "/decision"),
                "{\"decision\":\"" + decision + "\",\"motif\":\"" + motif + "\"}");
    }

    /** Événements Kafka portant cette clé. */
    List<JsonNode> evenements(String reference, int attendus) throws Exception {
        List<JsonNode> recus = new ArrayList<>();
        long fin = System.currentTimeMillis() + 10_000;
        while (recus.size() < attendus && System.currentTimeMillis() < fin) {
            for (ConsumerRecord<String, String> r : consommateur.poll(Duration.ofMillis(200))) {
                if (reference.equals(r.key())) recus.add(json.readTree(r.value()));
            }
        }
        return recus;
    }

    @Test
    void depotPuisDecisionPublientDeuxEvenements() throws Exception {
        String ref = deposer(alice);
        mvc.perform(get("/api/credits/" + ref).with(alice)).andExpect(jsonPath("$.statut").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.canal").value("ANGULAR"));
        mvc.perform(decision(ref, "ACCEPTEE", "Dossier solide").with(conseiller)).andExpect(status().isOk());

        List<JsonNode> recus = evenements(ref, 2);
        assertThat(recus).extracting(e -> e.get("type").asText()).containsExactly("DEMANDE_CREEE", "DEMANDE_TRAITEE");
        assertThat(recus.get(0).get("eventId")).isNotEqualTo(recus.get(1).get("eventId"));
        assertThat(recus.get(1).get("statut").asText()).isEqualTo("ACCEPTEE");
        assertThat(recus.get(1).get("clientId").asText()).isEqualTo("id-alice");
        assertThat(recus.get(1).get("dateDecision").isTextual()).isTrue();
    }

    @Test
    void uneDemandeTraiteeConserveSaDecision() throws Exception {
        String ref = deposer(alice);
        mvc.perform(decision(ref, "REFUSEE", "Revenus insuffisants").with(conseiller)).andExpect(status().isOk());
        mvc.perform(decision(ref, "ACCEPTEE", "Autre avis").with(conseiller)).andExpect(status().isConflict());
        mvc.perform(get("/api/credits/" + ref).with(alice)).andExpect(jsonPath("$.statut").value("REFUSEE"))
                .andExpect(jsonPath("$.motif").value("Revenus insuffisants"));
    }

    @Test
    void decisionInvalideRefusee() throws Exception {
        String ref = deposer(alice);
        mvc.perform(decision(ref, "ACCEPTEE", " ").with(conseiller)).andExpect(status().isBadRequest());
        mvc.perform(decision(ref, "EN_ATTENTE", "motif").with(conseiller)).andExpect(status().isBadRequest());
        mvc.perform(decision("CR-INCONNUE", "ACCEPTEE", "motif").with(conseiller)).andExpect(status().isNotFound());
    }

    @Test
    void droitsAppliquesCoteServeur() throws Exception {
        String ref = deposer(alice);
        mvc.perform(get("/api/credits/" + ref)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/credits/" + ref).with(bob)).andExpect(status().isForbidden());
        mvc.perform(get("/api/credits/" + ref).with(conseiller)).andExpect(status().isOk());
        mvc.perform(get("/api/credits").with(alice)).andExpect(status().isForbidden());
        mvc.perform(get("/api/credits/stats").with(alice)).andExpect(status().isForbidden());
        mvc.perform(decision(ref, "ACCEPTEE", "moi-même").with(alice)).andExpect(status().isForbidden());
        mvc.perform(corps(post("/api/credits"), "{\"montant\":50000,\"dureeMois\":24}").with(conseiller))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/telegram/credits?chatId=1").with(alice)).andExpect(status().isForbidden());
        mvc.perform(get("/api/credits/mes-demandes").with(bob)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/credits/mes-demandes").with(alice)).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void depotInvalideNEstPasEnregistre() throws Exception {
        for (String c : List.of("{\"montant\":10,\"dureeMois\":24}", "{\"montant\":50000,\"dureeMois\":2}",
                "{\"montant\":5000.123,\"dureeMois\":24}", "{\"dureeMois\":24}")) {
            mvc.perform(corps(post("/api/credits"), c).with(alice)).andExpect(status().isBadRequest());
        }
        assertThat(demandes.count()).isZero();
    }

    @Test
    void depotTelegramRattacheAuClientAssocie() throws Exception {
        String depot = "{\"chatId\":77,\"montant\":20000,\"dureeMois\":12}";
        mvc.perform(corps(post("/api/telegram/credits"), depot).with(bot)).andExpect(status().isNotFound());

        String code = lire(post("/api/telegram/code").with(alice), 201).get("code").asText();
        String association = "{\"code\":\"" + code + "\",\"chatId\":77}";
        mvc.perform(corps(post("/api/telegram/associations"), association).with(bot)).andExpect(status().isOk());
        // Le code ne sert qu'une fois
        mvc.perform(corps(post("/api/telegram/associations"), association).with(bot)).andExpect(status().isBadRequest());
        // L'association seule ne crée aucune demande
        assertThat(demandes.count()).isZero();

        String ref = lire(corps(post("/api/telegram/credits"), depot).with(bot), 201).get("reference").asText();
        mvc.perform(get("/api/credits/mes-demandes").with(alice))
                .andExpect(jsonPath("$[0].reference").value(ref)).andExpect(jsonPath("$[0].canal").value("TELEGRAM"));
        assertThat(evenements(ref, 1)).hasSize(1);
    }

    @Test
    void codeExpireRefuse() throws Exception {
        codes.save(new CodeAssociation("EXPIRE22", "id-alice", "alice", Instant.now().minusSeconds(1)));
        mvc.perform(corps(post("/api/telegram/associations"), "{\"code\":\"EXPIRE22\",\"chatId\":77}").with(bot))
                .andExpect(status().isBadRequest());
    }

    @Test
    void statistiquesFiltreesParPeriode() throws Exception {
        mvc.perform(get("/api/credits/stats").with(conseiller)).andExpect(jsonPath("$.delaiMoyenSecondes").isEmpty());
        String a = deposer(alice);
        String r = deposer(alice);
        deposer(bob);
        mvc.perform(decision(a, "ACCEPTEE", "ok").with(conseiller));
        mvc.perform(decision(r, "REFUSEE", "non").with(conseiller));
        LocalDate jour = LocalDate.now(java.time.ZoneId.of("Africa/Casablanca"));
        mvc.perform(get("/api/credits/stats?du=" + jour + "&au=" + jour).with(conseiller))
                .andExpect(jsonPath("$.enAttente").value(1)).andExpect(jsonPath("$.acceptees").value(1))
                .andExpect(jsonPath("$.refusees").value(1)).andExpect(jsonPath("$.delaiMoyenSecondes").isNumber());
        mvc.perform(get("/api/credits/stats?du=" + jour.plusDays(1)).with(conseiller))
                .andExpect(jsonPath("$.enAttente").value(0)).andExpect(jsonPath("$.acceptees").value(0));
        mvc.perform(get("/api/credits/stats?du=" + jour + "&au=" + jour.minusDays(1)).with(conseiller))
                .andExpect(status().isBadRequest());
    }
}
