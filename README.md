# NutriFit — Android App · Notes techniques

> Ce fichier résume l'architecture, les choix techniques, et les points critiques du projet
> à destination d'un autre assistant IA (Claude ou autre) pour reprendre le travail.

---

## 1. Présentation rapide

Application Android native Kotlin de gestion nutrition & fitness.  
Elle se connecte à un backend **Spring Boot** qui tourne sur le port **8081**.

| Élément | Valeur |
|---|---|
| Package | `tn.rnu.isetr.nutritionfitness` |
| minSdk | 27 |
| targetSdk | 36 |
| Langage | Kotlin |
| UI | XML Views (pas Jetpack Compose) |
| Thème | `Theme.Material3.DayNight.NoActionBar` |

---

## 2. Architecture des écrans

```
MainActivity (login)
    │
    ├── RegisterActivity (inscription)
    ├── ForgotPasswordActivity (mot de passe oublié)
    │       └── ResetPasswordActivity (saisie du token + nouveau mdp)
    │
    └── HomeActivity (après login réussi)
            └── DrawerLayout avec 3 sections inflées dans un FrameLayout :
                    ├── view_home_welcome.xml       (page d'accueil "Bonjour")
                    ├── view_profil_personnel.xml   (nom, prénom, email, téléphone)
                    ├── view_profil_physique.xml    (âge, poids, taille, sexe)
                    └── view_objectifs.xml          (objectif fitness)
```

**Important :** `ProfileActivity.kt` existe encore dans le projet mais n'est plus utilisé.
Toute la logique profil est maintenant dans `HomeActivity.kt`.

---

## 3. Communication réseau (Retrofit)

### Base URL
```
http://10.0.2.2:8081/
```
- `10.0.2.2` = adresse spéciale de l'émulateur Android → redirige vers `localhost` de la machine hôte.
- Sur un **téléphone physique**, remplacer par l'IP LAN du PC (ex: `192.168.1.XX`).

### Authentification
**Session cookie** (pas de JWT/Bearer token).  
OkHttp est configuré avec `JavaNetCookieJar` + `CookiePolicy.ACCEPT_ALL`.  
Le cookie de session (JSESSIONID) est automatiquement envoyé après login.

### Tous les endpoints (ApiService.kt)

| Méthode | URL | Fonction |
|---|---|---|
| POST | `api/auth/register` | Inscription |
| POST | `api/auth/login` | Connexion email/mdp |
| POST | `api/auth/google` | Connexion Google (idToken) |
| POST | `api/auth/logout` | Déconnexion |
| GET | `api/clients/profil` | Charger le profil |
| PUT | `api/clients/profil` | Modifier le profil |
| DELETE | `api/clients/profil` | Supprimer le compte |
| POST | `api/auth/forgot-password` | Demande reset mdp |
| GET | `api/auth/reset-password?token=` | Vérifier le token |
| POST | `api/auth/reset-password` | Appliquer le nouveau mdp |

### Modèles de requête (tous dans ApiService.kt)

```kotlin
RegisterRequest(nom, prenom, email, numTel, motDePasse, age, sexe, objectif, poids, taille)
LoginRequest(email, motDePasse)
GoogleLoginRequest(idToken)               // pour la connexion Google
ForgotPasswordRequest(email)
ResetPasswordRequest(token, nouveauMotDePasse)
ProfileRequest(nom, prenom, age, poids, taille, sexe, objectif)
```

Toutes les réponses sont `Response<JsonObject>` — pas de data classes de réponse.  
Les valeurs sont extraites avec `JsonObject.stringValue(key)` défini dans `UiHelpers.kt`.

### Valeurs valides pour les champs backend

| Champ | Valeurs acceptées |
|---|---|
| `sexe` | `"HOMME"` ou `"FEMME"` |
| `objectif` | `"perdre_poids"`, `"gagne_poids"`, `"maintenir_masse"`, `"ameliorer_condition"` |

---

## 4. Google Sign-In — Points critiques

### Dépendances (app/build.gradle.kts)
```kotlin
implementation("androidx.credentials:credentials:1.6.0")
implementation("androidx.credentials:credentials-play-services-auth:1.6.0")
implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
```

### Client ID Google (strings.xml)
```xml
<string name="google_web_client_id">
    850298615839-esguqpvj418qutfo66ues15ri9tej6be.apps.googleusercontent.com
</string>
```
C'est le **Web Client ID** (pas l'Android Client ID) — obligatoire pour obtenir un `idToken` valide.

### Flux de connexion Google (MainActivity.kt)
```
1. GetGoogleIdOption → configure la demande avec le Web Client ID
2. GetCredentialRequest → encapsule l'option
3. CredentialManager.create(context).getCredential() → ouvre le sélecteur de compte Google
4. result.credential → doit être CustomCredential de type TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
5. GoogleIdTokenCredential.createFrom(data).idToken → extrait le token
6. POST api/auth/google avec { idToken: "..." } → le backend vérifie avec Google et crée la session
7. navigateHome(response.body()) → même navigation que le login classique
```

### Ce que le backend doit faire côté Spring Boot
- Recevoir `{ "idToken": "..." }` sur `POST /api/auth/google`
- Valider le token avec l'API Google
- Créer ou retrouver le client correspondant
- Retourner la même structure JSON que le login classique (avec `nom`, `prenom`, `email`, `objectif`)
- Démarrer une session (le cookie sera retenu par OkHttp)

### Erreurs fréquentes Google Sign-In
- `GetCredentialException` → l'utilisateur a annulé, ou aucun compte Google configuré sur l'appareil
- "Type d'identifiant Google non reconnu" → le credential retourné n'est pas un `GoogleIdTokenCredential`
- Bouton Google muet → vérifier que `google_web_client_id` est correct et que l'app est enregistrée dans Google Cloud Console avec le bon SHA-1

---

## 5. Validation des champs (UiHelpers.kt)

Toutes les règles de validation sont centralisées dans `UiHelpers.kt` :

| Règle | Détail |
|---|---|
| `requiredRule(label)` | Champ non vide |
| `emailRule()` | Présence du `@` et d'un domaine |
| `phoneRule(8)` | Exactement 8 chiffres |
| `passwordRule()` | 8 à 12 caractères, 1 maj, 1 min, 1 chiffre, 1 symbole |
| `intRule(label, min, max)` | Entier dans un intervalle |
| `doubleRule(label, min, max)` | Décimal dans un intervalle |

**Comportement `setupValidation(errorView, rule)` :**
- Valide quand le champ perd le focus (`onFocusChangeListener`)
- Une fois visité, valide à chaque frappe si le champ est actif (`isFocused && visited`)
- Empêche les faux positifs des champs `number`/`numberDecimal` (Android reformate le texte en interne)

**`validateNow(errorView, rule)`** : valide immédiatement, retourne `Boolean` — utilisé au clic du bouton Soumettre.

---

## 6. Palette de couleurs

| Usage | Couleur |
|---|---|
| Fond principal | `#F0F7F2` (vert très clair) |
| Header / toolbar | `#194130` (vert foncé) |
| Bouton principal | `#39795A` (vert moyen) |
| Texte secondaire | `#59665D` (gris-vert) |
| Sous-titre header | `#A8D5B5` (vert clair) |
| Erreur | `#B3261E` (rouge Material) |
| Succès | `#2E7D32` (vert succès) |
| Fond champ | `#F4FAF6` + bordure `#C8E6C9` |

### Drawables réutilisables
- `input_rounded.xml` — fond de champ arrondi (radius 12dp)
- `card_white_rounded.xml` — carte blanche (radius 20dp)
- `circle_green_light.xml` — cercle ovale `#A8D5B5`

---

## 7. Navigation dans HomeActivity

`HomeActivity` gère tout avec un `DrawerLayout` + `ActionBarDrawerToggle`.  
Les sections sont des layouts XML gonflés dans un `FrameLayout` central (pas de Fragments).

```kotlin
// Ouverture/fermeture du drawer → géré par ActionBarDrawerToggle (icône hamburger automatique)
// Largeur du drawer → fixée à screenWidth / 2 via drawerLayout.post { }

enum class Section { WELCOME, PROFIL_PERSONNEL, PROFIL_PHYSIQUE, OBJECTIFS }
fun showSection(section: Section) { contentFrame.removeAllViews(); inflater.inflate(...) }
```

**Données du profil** sont cachées dans des variables `cached*` dans `HomeActivity`.  
Elles sont chargées depuis le serveur au démarrage (`loadProfile()`) et mises à jour après chaque `updateProfile()` réussi.

**Après confirmation réussie** (les 3 sections) → message vert affiché 1,2 secondes → retour automatique à la page `WELCOME` via `Handler(mainLooper).postDelayed(...)`.

---

## 8. Points d'attention pour le backend Spring Boot

- L'endpoint `GET /api/clients/profil` **doit exister** — `HomeActivity.loadProfile()` l'appelle systématiquement.
- `PUT /api/clients/profil` attend les 7 champs de `ProfileRequest` même si seuls certains changent (merge côté Android avec les `cached*`).
- Le backend retourne parfois une erreur "Objectif invalide" — cas connu, mentionné dans le code.
- Sur émulateur : `BASE_URL = "http://10.0.2.2:8081/"` → Spring Boot doit écouter sur `0.0.0.0:8081` (pas seulement `localhost`).

---

## 9. Fichiers clés

| Fichier | Rôle |
|---|---|
| `MainActivity.kt` | Login email + Google Sign-In |
| `HomeActivity.kt` | Écran principal post-login, menu drawer, 3 sections profil |
| `RegisterActivity.kt` | Inscription |
| `ForgotPasswordActivity.kt` | Demande reset mot de passe |
| `ResetPasswordActivity.kt` | Saisie token + nouveau mot de passe |
| `ApiService.kt` | Tous les endpoints Retrofit + data classes requête |
| `RetrofitClient.kt` | Singleton OkHttp/Retrofit, cookie jar |
| `UiHelpers.kt` | Validation inline, `errorMessage()`, `stringValue()` |
| `activity_login.xml` | Page login (NutriFit, vert, carte blanche) |
| `activity_register.xml` | Inscription (même palette) |
| `view_home_welcome.xml` | Page "Bonjour" avec carte astuce |
| `view_profil_personnel/physique/objectifs.xml` | Formulaires profil |
| `input_rounded.xml` | Style champ arrondi vert |
| `card_white_rounded.xml` | Style carte blanche arrondie |
#   n u t r f i t _ m o b i l e _ v f  
 