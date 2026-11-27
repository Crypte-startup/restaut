# CRYPTY — Architecture & Modèle Opérationnel (Likasi, RDC)

## 1. Modèle Métier (Version 1)
- **Ville de lancement** : Likasi, Haut-Katanga, République Démocratique du Congo.
- **Devise** : Franc Congolais (`CDF`).
- **Langue** : Français.
- **Modèle de livraison** : Il n'existe **aucun réseau de livreurs indépendants**, aucune application coursier et aucune assignation automatique. Toutes les commandes passées par les clients sont récupérées et livrées personnellement par le fondateur de CRYPTY via le tableau de bord d'administration.
- **Suivi de commande** : L'écran de suivi affiche les **8 statuts officiels** mis à jour manuellement par le fondateur (`Commande envoyée`, `En attente de confirmation`, `Confirmée`, `En préparation`, `Prête à récupérer`, `Récupérée`, `En cours de livraison`, `Livrée`), ainsi que les statuts `Annulée` et `Remboursée`, sans fausse carte de livreur en mouvement.

## 2. Architecture Android Native
- **UI** : Jetpack Compose + Material Design 3 (`CryptyTheme`, polices locales `Plus Jakarta Sans` et `Inter`).
- **Navigation** : Navigation Compose avec clés typées `@Serializable` (`CryptyRoute`) et barre de navigation à 5 onglets (`Accueil`, `Explorer`, `Favoris`, `Commandes`, `Profil`).
- **Gestion d'état** : MVVM avec `CryptyViewModel` (`StateFlow` + `collectAsStateWithLifecycle`).
- **Persistance locale (Room + DataStore)** :
  - `CryptyDatabase` (Room) : cache catalogue restaurants/plats (navigation fluide même sur réseau mobile instable à Likasi), panier persistant, adresses enregistrées, historique des commandes, favoris, notifications.
  - `SessionPreferences` (DataStore) : jetons JWT, profil utilisateur, adresse par défaut, préférences de notification, mode backend (`PRODUCTION_API` vs `DEVELOPMENT_SANDBOX`).
- **Réseau (Retrofit + OkHttp + Moshi)** :
  - HTTPS strict (`usesCleartextTraffic="false"`).
  - `AuthInterceptor` injectant `Authorization: Bearer <jwt>`.
  - Prévention des doubles commandes via l'en-tête HTTP `Idempotency-Key`.
  - Revérification des prix et de la disponibilité côté serveur avant validation (`POST /cart/validate`).

## 3. Sécurité & Paiements
- Aucune clé secrète ni identifiant d'agrégateur Mobile Money n'est embarqué dans l'APK.
- M-Pesa, Airtel Money et Orange Money passent obligatoirement par l'API FastAPI et restent au statut `awaiting_verification` tant que le serveur n'a pas confirmé la transaction auprès de l'agrégateur officiel.
- Les moyens de paiement peuvent être activés ou désactivés dynamiquement par l'administrateur via `GET /config`.
