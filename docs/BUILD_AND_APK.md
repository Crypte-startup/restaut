# Guide de Compilation et Génération d'APK — CRYPTY

## 1. Prérequis
- Android Studio Ladybug / Meerkat ou Gradle CLI avec JDK 17+.
- Android SDK 36 (`minSdk = 24`, `targetSdk = 36`).

## 2. Configuration Firebase Cloud Messaging (optionnelle en local)
- Pour activer les notifications push FCM en production, placez votre fichier `google-services.json` dans `app/google-services.json`.
- Sans ce fichier, le projet compile et s'exécute sans erreur grâce au mode dégradé gracieux dans `CryptyApplication`.

## 3. Configuration de l'URL Backend FastAPI
- L'URL par défaut est définie dans `app/build.gradle.kts` via `BuildConfig.CRYPTY_API_BASE_URL`.
- Dans l'application, vous pouvez basculer entre **Mode Développement (Local)** et **API FastAPI (HTTPS)** depuis **Profil → Connexion Backend FastAPI**.

## 4. Générer un APK installable

### APK de Debug (test sur téléphone Android à Likasi)
```bash
gradle :app:assembleDebug
```
Fichier généré : `app/build/outputs/apk/debug/app-debug.apk`

### APK / App Bundle Release (signature Play Store)
Configurez les variables d'environnement `KEYSTORE_PATH`, `STORE_PASSWORD` et `KEY_PASSWORD`, puis exécutez :
```bash
gradle :app:assembleRelease
# ou pour Google Play (.aab) :
gradle :app:bundleRelease
```

## 5. Exécuter les tests unitaires et Robolectric
```bash
gradle :app:testDebugUnitTest
```
