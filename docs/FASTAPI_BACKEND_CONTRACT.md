# Contrat API FastAPI & Schéma PostgreSQL — CRYPTY

Base URL par défaut (`BuildConfig.CRYPTY_API_BASE_URL`) : `https://api.crypty.cd/v1/` (configurable depuis *Profil → Connexion Backend FastAPI*).

## 1. Endpoints REST FastAPI

| Méthode | Endpoint | Auth | Description |
|---|---|---|---|
| `GET` | `/config` | Public | Méthodes de paiement actives/désactivées, frais de service, zones/tarifs de livraison à Likasi (`delivery_zones`), coordonnées support configurables, bannière promo |
| `POST` | `/auth/otp/request` | Public | Envoi OTP SMS vers `+243XXXXXXXXX` (`purpose`: `login` \| `register`) |
| `POST` | `/auth/otp/verify` | Public | Vérifie OTP, crée ou connecte l'utilisateur, retourne `access_token` JWT + `refresh_token` |
| `POST` | `/auth/logout` | JWT | Révoque le refresh token |
| `GET` / `PUT` / `DELETE` | `/users/me` | JWT | Lecture, mise à jour ou suppression du profil client |
| `POST` | `/users/me/avatar` | JWT | Téléversement multipart (`avatar`) de la photo de profil, retourne `{ "profile_image": "..." }` |
| `GET` | `/restaurants` | Public | Liste des restaurants partenaires de Likasi (`?q=`, `?category=`) |
| `GET` | `/restaurants/{id}/meals` | Public | Menu d'un restaurant |
| `GET` | `/meals/popular` | Public | Plats populaires |
| `POST` | `/cart/validate` | JWT | Revérifie prix en CDF, disponibilité, frais du quartier (`delivery_neighborhood`, `zone_closed`, `zone_message`) et code promo côté serveur |
| `GET` / `POST` / `PUT` / `DELETE` | `/addresses` | JWT | Gestion des adresses à Likasi (quartier, avenue, repère, lat/lng, instructions) |
| `POST` | `/orders` | JWT | Création commande avec header `Idempotency-Key`, créneau horaire (`scheduled_slot_label`) et billet espèces (`cash_tendered_cdf`) |
| `GET` | `/orders`, `/orders/{id}` | JWT | Liste et suivi temps réel d'une commande |
| `POST` | `/orders/{id}/cancel` | JWT | Annulation si statut `commande_envoyee` ou `en_attente_confirmation` |
| `POST` | `/orders/{id}/review` | JWT | Évaluation restaurant (`restaurant_rating`) et livraison CRYPTY (`delivery_rating`) + commentaire après statut `livree` |
| `POST` | `/payments/mobile-money/initiate` | JWT | Démarre un paiement M-Pesa / Airtel Money / Orange Money via agrégateur agréé |
| `GET` | `/payments/{transaction_id}/status` | JWT | Vérification serveur du paiement |
| `POST` | `/notifications/fcm-token` | JWT | Enregistre le jeton Firebase Cloud Messaging Android |
| `POST` | `/support/tickets` | JWT | Création d'un ticket support client (général ou lié à une commande) |

## 2. Schéma PostgreSQL recommandé

```sql
CREATE TABLE users (
    id UUID PRIMARY KEY,
    full_name TEXT NOT NULL,
    phone_number VARCHAR(16) UNIQUE NOT NULL, -- +243XXXXXXXXX
    email TEXT DEFAULT '',
    profile_image TEXT,
    created_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE TABLE restaurants (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    description TEXT NOT NULL,
    image_url TEXT NOT NULL,
    address TEXT NOT NULL,
    opening_hours TEXT NOT NULL,
    is_open BOOLEAN NOT NULL DEFAULT TRUE,
    rating NUMERIC(2,1),
    estimated_delivery_minutes TEXT,
    delivery_fee_cdf BIGINT NOT NULL,
    categories TEXT[] NOT NULL,
    is_featured BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE meals (
    id TEXT PRIMARY KEY,
    restaurant_id TEXT NOT NULL REFERENCES restaurants(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    description TEXT NOT NULL,
    image_url TEXT NOT NULL,
    price_cdf BIGINT NOT NULL,
    category TEXT NOT NULL,
    available BOOLEAN NOT NULL DEFAULT TRUE,
    is_popular BOOLEAN NOT NULL DEFAULT FALSE,
    options_json JSONB NOT NULL DEFAULT '[]',
    extras_json JSONB NOT NULL DEFAULT '[]'
);

CREATE TABLE addresses (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    label TEXT NOT NULL,
    neighborhood TEXT NOT NULL,
    avenue TEXT DEFAULT '',
    landmark TEXT NOT NULL,
    latitude DOUBLE PRECISION,
    longitude DOUBLE PRECISION,
    instructions TEXT DEFAULT '',
    phone_number VARCHAR(16) NOT NULL,
    is_default BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE orders (
    id UUID PRIMARY KEY,
    idempotency_key UUID UNIQUE NOT NULL,
    reference VARCHAR(24) UNIQUE NOT NULL,
    restaurant_id TEXT NOT NULL REFERENCES restaurants(id),
    user_id UUID NOT NULL REFERENCES users(id),
    items_json JSONB NOT NULL,
    subtotal_cdf BIGINT NOT NULL,
    delivery_fee_cdf BIGINT NOT NULL,
    service_fee_cdf BIGINT NOT NULL DEFAULT 0,
    discount_cdf BIGINT NOT NULL DEFAULT 0,
    promo_code TEXT,
    total_cdf BIGINT NOT NULL,
    payment_method TEXT NOT NULL,
    payment_status TEXT NOT NULL,
    order_status TEXT NOT NULL,
    delivery_address_json JSONB NOT NULL,
    contact_phone VARCHAR(16) NOT NULL,
    refund_info TEXT,
    cancellation_reason TEXT,
    scheduled_slot_label TEXT,
    cash_tendered_cdf BIGINT,
    review_json JSONB,
    created_at TIMESTAMPTZ DEFAULT NOW()
);
```
