# E-Bank — Demandes de crédit

Projet de groupe (Pr. Mohamed YOUSSFI) : dépôt d'une demande de crédit depuis Angular ou Telegram (via MCP), décision du conseiller, événements Kafka et sécurité Keycloak.

## Services

| Service | Port | État |
|---|---|---|
| discovery-service (Eureka) | 8761 | fait |
| gateway-service | 9999 | routes faites, sécurité à ajouter |
| credit-service | 8081 | fait |
| notification-service | 8082 | à faire |
| mcp-server | 8083 | à faire |
| telegram-bot | 8084 | à faire |
| frontend Angular | 4200 | à faire |
| Keycloak | 8180 | realm à créer |
| Kafka | 9092 | topic `credit-events` créé par credit-service |

## Lancement

Prérequis : Java 21, Kafka sur le port 9092, Keycloak sur le port 8180. Démarrer Kafka avant credit-service, qui crée le topic au démarrage.

```
./mvnw package
java -jar discovery-service/target/discovery-service-1.0.0.jar
java -jar credit-service/target/credit-service-1.0.0.jar
java -jar gateway-service/target/gateway-service-1.0.0.jar
```

Sous Windows, utiliser `mvnw.cmd` à la place de `./mvnw`. Chaque service se lance dans son propre terminal.

## Kafka

- Topic : `credit-events`, 3 partitions, clé = référence de la demande.
- Les événements sont publiés après l'enregistrement en base.
- Adresse modifiable avec la variable `KAFKA_SERVERS`.

## Documentation

- [Contrats entre les services](docs/contrats.md)
- [Répartition et consignes](docs/consignes.md)

À compléter : comptes de démonstration, captures d'écran, scénarios testés, schéma d'architecture.
