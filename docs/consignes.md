# Répartition et consignes

| Partie | Membre | Branche |
|---|---|---|
| 1. Microservice crédit et socle | Lina Malak | `main` |
| 2. Keycloak, sécurité Gateway, notifications | à confirmer | `keycloak-notifications` |
| 3. Angular | à confirmer | `angular` |
| 4. Telegram, MCP, extension | à confirmer | `telegram-mcp` |

Avant de commencer, lisez [les contrats](contrats.md). Commitez chaque étape quand elle fonctionne, depuis votre propre compte. Ne mettez jamais de mot de passe réel ni de token Telegram dans le repo.

## Partie 2 : Keycloak, Gateway, notifications

1. Créer le realm `ebank-realm`, ses rôles et ses clients. Créer 3 utilisateurs fictifs : deux clients et un conseiller.
2. Exporter le realm dans `keycloak/`, sans secret réel. **À envoyer en premier : les autres en ont besoin.**
3. Sécuriser la Gateway comme serveur de ressources OAuth 2.0 (WebFlux, donc `SecurityWebFilterChain`). Laisser passer les requêtes CORS `OPTIONS`.
4. Créer `notification-service` (port 8082) avec sa propre base et l'ajouter au `pom.xml` parent.
5. Consommer `credit-events` et ne garder que `DEMANDE_TRAITEE`. Mettre `eventId` en clé unique pour éviter les doublons.
6. Exposer `GET /api/notifications`, filtré sur le `sub` du jeton.

À vérifier : le même événement reçu deux fois donne une seule notification ; un événement publié pendant l'arrêt du service est traité au redémarrage (`auto-offset-reset=earliest` et un `group-id` fixe).

## Partie 3 : Angular

1. Créer l'application dans `frontend/` et la connexion Keycloak (client `ebank-angular`).
2. Ajouter un intercepteur qui envoie le jeton uniquement à la Gateway.
3. Espace client : formulaire avec confirmation puis référence, liste des demandes, notifications, bouton « Associer Telegram » qui affiche le code.
4. Espace conseiller : liste, accepter ou refuser avec motif, tableau de bord et filtre par période.
5. Protéger les pages par rôle. La vraie protection reste côté serveur.

En attendant le realm, commencez par les écrans avec des données fictives.

## Partie 4 : Telegram, MCP, extension

1. Créer `mcp-server` (port 8083, écoute sur `127.0.0.1` seulement) avec Spring AI et trois outils : associer un compte, déposer une demande, suivre ses demandes (extension choisie).
2. Le serveur MCP obtient un jeton avec le client `ebank-mcp` (client credentials) et appelle `/api/telegram/**`.
3. Créer `telegram-bot` (port 8084). Le token vient de la variable `TELEGRAM_BOT_TOKEN`.
4. Conversation : `/start CODE`, montant, durée, récapitulatif, puis attente d'un « OUI ». N'appeler l'outil de dépôt qu'après ce « OUI », une seule fois.
5. Le `chatId` vient toujours de Telegram, jamais du texte écrit par l'utilisateur ni d'un modèle d'IA.
6. Si le service est arrêté, afficher un message clair au client.

À vérifier : une conversation interrompue avant « OUI » ne crée aucune demande.

## Assemblage

Quand les parties sont fusionnées, dérouler ensemble les scénarios de la section 3 du sujet, prendre les captures, puis terminer le README, le schéma d'architecture et le rapport.
