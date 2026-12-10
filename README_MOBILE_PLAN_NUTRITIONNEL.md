# Guide Fonctionnel & Technique Mobile (Android) — Consultation du Plan Nutritionnel

> **Public cible :** Équipe de développement mobile Android (Kotlin)  
> **Projet :** `AppSuivieNutritionnelFitness` — Complément mobile de la plateforme Web React (`nutrition-fitness-web`) et du backend Spring Boot (`port 8081`)  
> **Objectif :** Permettre au client authentifié de consulter en temps réel, depuis son smartphone Android, le véritable plan nutritionnel hebdomadaire attribué par son nutritionniste depuis l'interface Web.

---

## Sommaire

1. [Présentation et objectif de la fonctionnalité](#1-présentation-et-objectif-de-la-fonctionnalité)
2. [Parcours utilisateur et étapes de navigation](#2-parcours-utilisateur-et-étapes-de-navigation)
3. [Description détaillée des interfaces mobiles (UI/UX)](#3-description-détaillée-des-interfaces-mobiles-uiux)
4. [Comportements en cas d'absence de plan ou d'erreur](#4-comportements-en-cas-dabsence-de-plan-ou-derreur)
5. [Directives de design mobile (modernité, lisibilité et ergonomie)](#5-directives-de-design-mobile-modernité-lisibilité-et-ergonomie)
6. [Modèle de données et base de données Web existante](#6-modèle-de-données-et-base-de-données-web-existante)
7. [Intégration API REST & Contrat Backend → Android](#7-intégration-api-rest--contrat-backend--android)
8. [Modèles Kotlin et implémentation réseau (OkHttp / Retrofit)](#8-modèles-kotlin-et-implémentation-réseau-okhttp--retrofit)
9. [Règles métier, calculs et critères d'acceptation](#9-règles-métier-calculs-et-critères-dacceptation)

---

## 1. Présentation et objectif de la fonctionnalité

Dans l'écosystème **AppSuivieNutritionnelFitness** :
- **Sur la plateforme Web React (`nutrition-fitness-web`)**, le nutritionniste (un compte `professionnel` avec `type = "nutritionniste"`) sélectionne un client dans son tableau de bord (`MesClients.jsx`) et lui compose un programme alimentaire hebdomadaire sur la page `PlanNutritionnel.jsx` (`/clients/:clientId/plan`). Lorsqu'il clique sur **« Enregistrer »**, le frontend appelle `POST /api/pro/clients/{clientId}/plan`, ce qui persiste le plan dans la base MySQL (`plan_nutritionnel` et `plan_repas`).
- **Sur l'application mobile Android**, le client doit pouvoir consulter ce plan attribué par son nutritionniste de façon fluide, claire et intuitive.

### Principes fondamentaux
1. **Données 100 % réelles :** L'application mobile doit impérativement récupérer le plan attribué au client connecté depuis l'API backend (base MySQL). **Aucune donnée statique, codée en dur ou fictive ne doit être affichée.**
2. **Consultation en lecture seule :** Le client consulte son plan hebdomadaire, ses repas, la composition en aliments/quantités de chaque plat et les recommandations de son nutritionniste ; il ne modifie pas le plan depuis le mobile.
3. **Synchronisation immédiate :** À chaque ouverture de l'écran du plan (ou via un glissement pour actualiser / *pull-to-refresh*), l'application récupère la dernière version enregistrée par le nutritionniste (puisque le backend remplace l'ancien plan à chaque nouvel enregistrement et lit `findLatestByClientId`).

---

## 2. Parcours utilisateur et étapes de navigation

```
┌─────────────────────────────────────────────────────────────────────────┐
│ 1. ÉCRAN DE CONNEXION                                                   │
│    POST /api/auth/login  ou  POST /api/auth/google                      │
│    → Le backend crée la session HTTP (cookie JSESSIONID + clientId)     │
│    → Retourne : id, nom, prenom, email, objectif, emailVerifie          │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │ Succès (HTTP 200)
                                    ▼
┌─────────────────────────────────────────────────────────────────────────┐
│ 2. ÉCRAN D'ACCUEIL CLIENT (Post-Authentification)                       │
│    • Affiche : « Bonjour, [Prénom du client] ! »                        │
│    • Affiche le bouton principal bien visible :                         │
│      [ 🥗 Consulter mon plan nutritionnel ]                             │
│    • (Rappel si emailVerifie == false / profil incomplet si Google)     │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │ Clic sur « Consulter mon plan nutritionnel »
                                    ▼
┌─────────────────────────────────────────────────────────────────────────┐
│ 3. CHARGEMENT DU PLAN (Appel API authentifié avec JSESSIONID)           │
│    • Affichage d'un indicateur de chargement (loader / skeleton)        │
└──────────┬────────────────────────┬────────────────────────┬────────────┘
           │                        │                        │
     Plan trouvé              Aucun plan trouvé         Erreur / 401
     (plan != null)           (plan == null ou          (session expirée
           │                   repas vides)              ou réseau KO)
           ▼                        ▼                        ▼
┌──────────────────────┐ ┌─────────────────────┐ ┌────────────────────────┐
│ 4A. MON PLAN         │ │ 4B. ÉTAT VIDE       │ │ 4C. ÉTAT D'ERREUR      │
│     NUTRITIONNEL     │ │ • Message clair :   │ │ • 401 → redirection    │
│ • Infos du plan &    │ │   aucun plan        │ │   vers Connexion       │
│   recommandations    │ │   attribué          │ │ • Réseau → message +   │
│ • Onglets 7 jours    │ │ • Bouton Actualiser │ │   bouton Réessayer     │
│   (Lundi → Dimanche) │ │ • Lien Messagerie   │ └────────────────────────┘
│ • Repas du jour :    │ │   (optionnel)       │
│   Petit-déj / Déj /  │ └─────────────────────┘
│   Dîner (+Collation) │
│ • Totaux du jour     │
└──────────┬───────────┘
           │ Clic sur un repas / plat (ou carte dépliable)
           ▼
┌─────────────────────────────────────────────────────────────────────────┐
│ 5. DÉTAIL D'UN REPAS / PLAT                                             │
│    • Nom du plat, type de repas, nombre de portions (nbPortions)        │
│    • Valeurs nutritionnelles du repas (kcal, prot., gluc., lip.)        │
│    • Liste complète des aliments & quantités réelles (en g / unités)    │
│    • Description et instructions de préparation (si renseignées)        │
└─────────────────────────────────────────────────────────────────────────┘
```

### Étapes détaillées de navigation
1. **Authentification :** Le client se connecte via `POST /api/auth/login` ou `POST /api/auth/google`. Le prénom (`prenom`) est conservé en mémoire de session / état UI (ou récupéré via `GET /api/clients/profil`).
2. **Arrivée sur l'écran d'accueil :** Dès la connexion réussie, le client voit le message d'accueil personnalisé **`Bonjour, [Prénom du client] !`** et le bouton d'action **`Consulter mon plan nutritionnel`**.
3. **Ouverture du plan :** L'appui sur **`Consulter mon plan nutritionnel`** ouvre l'écran **`Mon Plan Nutritionnel`** (avec bouton retour `←` vers l'accueil).
4. **Sélection du jour :** Par défaut, l'écran sélectionne automatiquement le **jour actuel de la semaine** (`1` = Lundi … `7` = Dimanche). L'utilisateur peut basculer librement d'un jour à l'autre via les onglets de la semaine.
5. **Consultation des aliments et quantités :** En touchant un repas (ou en dépliant sa carte), le client accède à la liste exacte des aliments qui composent le plat et à leurs quantités adaptées au nombre de portions.

---

## 3. Description détaillée des interfaces mobiles (UI/UX)

### 3.1 Écran 1 — Accueil Client (Post-Authentification)

C'est le premier écran affiché immédiatement après la connexion réussie.

| Élément d'interface | Source de données / Règle d'affichage | Comportement attendu |
|---|---|---|
| **Message de bienvenue** | Champ `prenom` issu de `/api/auth/login`, `/api/auth/google` ou `/api/clients/profil` | Texte exact bien mis en avant : **`Bonjour, [Prénom du client] !`** (ex. `Bonjour, Mohamed !`). Si `prenom` est exceptionnellement vide, afficher `Bonjour !`. |
| **Sous-titre / Rappel profil** *(discret)* | Champ `objectif` du client (si non null) | Badge lisible affichant l'objectif en français (`Perdre du poids`, `Prendre du poids`, `Maintenir le poids`, `Améliorer sa condition`). |
| **Bannière vérification email** *(conditionnel)* | Champ `emailVerifie` | Affichée uniquement si `emailVerifie == false` : invite discrète à vérifier son adresse email. |
| **Bouton principal d'accès au plan** | Action de navigation locale | Bouton large, contrasté et immédiatement visible sans avoir à défiler, libellé : **`Consulter mon plan nutritionnel`**. Redirige vers l'écran **Mon Plan Nutritionnel**. |
| **Autres accès existants** *(cohérence applicative)* | Endpoints existants (`ClientController`, `MessageController`) | Accès secondaires clairement hiérarchisés en dessous (ex. *Mes séances sportives*, *Messagerie*, *Mon profil*), sans concurrencer visuellement le bouton principal du plan nutritionnel. |

> **Exigence visuelle :** Le message `Bonjour, [Prénom du client] !` et le bouton `Consulter mon plan nutritionnel` doivent apparaître **au-dessus de la ligne de flottaison** (*above the fold*) dès l'arrivée sur l'écran, sur toutes les tailles d'écran Android.

---

### 3.2 Écran 2 — Mon Plan Nutritionnel

Cet écran affiche le contenu complet du plan attribué au client connecté.

#### A. En-tête du plan (Résumé général)
- **Titre du plan :** `plan.titre` (ex. `Plan — Mohamed Ben Ali` ; si vide, afficher `Mon Plan Nutritionnel`).
- **Période du plan :** `dateDebut` → `dateFin` formatées lisiblement en français (ex. `Du 10 nov. au 16 nov. 2026`). Si `dateFin` est `null`, afficher `À partir du [dateDebut]`.
- **Nutritionniste & Objectif :**
  - Nom du nutritionniste créateur (`nutritionniste.prenom` + `nutritionniste.nom`, ex. `Suivi par Dr. Sarra Ben Ahmed`).
  - Libellé de l'objectif du plan (`objectif.nomFr`, ex. `Perdre du poids`).
- **Cible journalière globale *(si renseignée en base)* :**
  - Si `kcalCible != null` : afficher l'objectif calorique quotidien (ex. `Objectif : 2 000 kcal / jour`).
  - Si `proteinesCible`, `glucidesCible`, `lipidesCible` sont non nulls : afficher les cibles en grammes.

#### B. Bloc « Recommandations du nutritionniste »
- **Source :** colonne `plan_nutritionnel.notes`.
- **Affichage :**
  - Carte mise en valeur avec une icône dédiée (ex. note/conseil médical) et le titre **`Recommandations de votre nutritionniste`**.
  - Affiche le texte complet de `notes` avec retour à la ligne préservé (repliable si le texte dépasse 4 lignes avec un lien *« Lire la suite »*).
  - **Si `notes` est `null` ou vide :** ne pas afficher de faux texte ; soit masquer la carte, soit afficher un message discret *« Aucune note spécifique ajoutée pour cette semaine. »*.

#### C. Sélecteur des jours de la semaine
- **Source :** colonne `plan_repas.jour` (`1` à `7`).
- **Affichage :** Barre horizontale scrollable ou grille à 7 pastilles/onglets :
  - `1` → **Lun** (`Lundi`)
  - `2` → **Mar** (`Mardi`)
  - `3` → **Mer** (`Mercredi`)
  - `4` → **Jeu** (`Jeudi`)
  - `5` → **Ven** (`Vendredi`)
  - `6` → **Sam** (`Samedi`)
  - `7` → **Dim** (`Dimanche`)
- **Ergonomie :**
  - Sélection automatique du jour courant à l'ouverture (ex. mercredi → `3`).
  - Un petit point indicateur sous le jour signale les jours qui possèdent au moins un repas planifié.
  - Changement de jour instantané au clic (ou par glissement horizontal).

#### D. Totaux nutritionnels de la journée sélectionnée
- Calculés dynamiquement à partir des repas planifiés pour le jour affiché (en tenant compte de `nbPortions`) :
  - **Calories totales du jour (`kcal`)** (avec barre de progression par rapport à `kcalCible` si `kcalCible != null`).
  - **Macronutriments du jour :** Protéines (`g`), Glucides (`g`), Lipides (`g`), affichés sous forme de pastilles distinctes et lisibles.

#### E. Liste des repas de la journée
Pour le jour sélectionné, afficher les créneaux dans l'ordre chronologique naturel :
1. **Petit-déjeuner** (`typeRepas == "PETIT_DEJEUNER"`)
2. **Déjeuner** (`typeRepas == "DEJEUNER"`)
3. **Dîner** (`typeRepas == "DINER"`)
4. **Collation** (`typeRepas == "COLLATION"`) — *à afficher uniquement si au moins un créneau `COLLATION` est présent dans le plan du jour (la table et l'enum backend supportent `COLLATION`, tandis que l'éditeur Web actuel `PlanNutritionnel.jsx` planifie par défaut les 3 repas principaux).*

**Contenu de chaque carte Repas :**
- **Badge / En-tête du créneau :** Icône + libellé (`Petit-déjeuner`, `Déjeuner`, `Dîner`).
- **Nom du plat :** `platNom` (`plat.nomFr`) + image principale (`plat_image` / `media.url`) en vignette si disponible.
- **Portion(s) attribuée(s) :** `nbPortions` (ex. `1 portion` ou `1,5 portions`).
- **Valeurs nutritionnelles du repas :** `kcal × nbPortions`, `proteines × nbPortions`, `glucides × nbPortions`, `lipides × nbPortions`.
- **Aperçu / Liste des aliments et quantités :**
  - Chaque ingrédient du plat (`plat_aliment` → `aliment`) avec son nom (`nomFr`) et sa **quantité calculée pour les portions attribuées** : `quantiteG × nbPortions` en grammes (ex. `Poulet grillé — 150 g`).
  - Si des unités locales existent dans `unite_mesure` (ex. `1 louche = 150 g`), les afficher en complément entre parenthèses si pertinentes.
- **Si un créneau du jour n'a pas de plat attribué :** Afficher une ligne sobre *« Aucun repas planifié pour ce créneau »* afin que le client sache clairement qu'il ne s'agit pas d'un bug de chargement.

---

### 3.3 Écran / Feuille de détail d'un repas (Bottom Sheet ou Écran dédié)

Accessible au clic sur n'importe quelle carte de repas pour offrir une lecture confortable sans surcharger la vue journalière :
- **Photo du plat** (si `imageUrl` / `media` présent, sinon visuel neutre soigné).
- **Titre complet du plat** (`nomFr`, et `nomAr` en option si souhaité), **type de repas**, **nombre de portions (`nbPortions`)**.
- **Tableau / Grille nutritionnelle détaillée :** Calories (`kcal`), Protéines (`g`), Glucides (`g`), Lipides (`g`), Fibres (`g`).
- **Section « Aliments et quantités » :**
  - Liste claire de chaque aliment (`aliment.nomFr`), quantité exacte en grammes (`quantiteG × nbPortions`), et apport calorique/macro de chaque ingrédient.
- **Section « Préparation & description » :**
  - `plat.description` et `plat.instructions` si non vides.

---

## 4. Comportements en cas d'absence de plan ou d'erreur

L'application doit traiter proprement tous les cas où aucun plan exploitable n'est disponible, **sans crash et sans afficher de données factices** :

| Situation | Réponse attendue de l'API | Comportement UI Mobile |
|---|---|---|
| **Aucun plan attribué au client** | `plan == null` (ou HTTP `200` avec `{ "plan": null, "message": "..." }`) | Afficher un **écran d'état vide (*Empty State*)** clair et rassurant :<br>• Icône/illustration neutre (assiette / calendrier).<br>• Titre : **« Aucun plan nutritionnel attribué »**.<br>• Texte : *« Votre nutritionniste n'a pas encore créé votre plan alimentaire pour cette semaine. Revenez un peu plus tard ou envoyez-lui un message. »*<br>• Bouton **« Actualiser »** (relance l'appel API).<br>• Bouton secondaire **« Contacter mon nutritionniste »** (si le module messagerie est intégré). |
| **Plan existant mais liste `repas` vide** | `plan != null` et `repas = []` | Traiter comme un plan en cours de préparation : afficher un message similaire (*« Votre plan est en cours de préparation par votre nutritionniste. »*) + bouton **« Actualiser »**, tout en affichant `notes` si présentes. |
| **Session expirée / Non authentifié** | HTTP `401 Unauthorized` | Effacer l'état de session local, informer brièvement l'utilisateur (*« Votre session a expiré, veuillez vous reconnecter. »*) et rediriger vers l'écran de connexion. |
| **Erreur réseau / Serveur injoignable** | Timeout / `IOException` / HTTP `5xx` | Afficher un message compréhensible (*« Impossible de récupérer votre plan nutritionnel. Vérifiez votre connexion internet. »*) avec un bouton **« Réessayer »**. |
| **Temps de chargement** | Requête en cours | Afficher un indicateur de chargement fluide (shimmer ou `CircularProgressIndicator`) — ne jamais afficher brièvement l'écran « Aucun plan » avant la fin de la requête. |

---

## 5. Directives de design mobile (modernité, lisibilité et ergonomie)

L'interface mobile doit être **moderne, très lisible, claire, intuitive et facile à utiliser** au quotidien (y compris en cuisinant ou en faisant ses courses), tout en restant visuellement cohérente avec la plateforme Web React :

### Palette de couleurs recommandée (alignée sur `nutrition-fitness-web/src/index.css`)
- **Couleur primaire :** Vert forêt `#2D5A27` (boutons principaux, jour actif, titres importants)
- **Couleur d'accent :** Vert sauge / lime `#7BC142` (badges validés, barres de progression, accents positifs)
- **Fond d'écran :** Crème très doux `#F5F0E8` ou gris très clair `#F8F9F6`
- **Surface des cartes :** Blanc pur `#FFFFFF` avec bordure subtile `#E5E0D8` et coins arrondis (`16.dp`)
- **Texte principal :** Noir charbon `#1A1A1A`
- **Texte secondaire :** Gris neutre `#6B7280`
- **Mise en avant des macros :** Pastilles colorées douces et distinctes (ex. Calories en ambre/vert foncé, Protéines en bleu doux, Glucides en orange doux, Lipides en violet/olive doux) pour une lecture d'un coup d'œil.

### Règles d'ergonomie Android (Material Design 3 / Jetpack Compose)
1. **Lisibilité immédiate :** Tailles de police confortables (`16sp` minimum pour le corps de texte, `20–24sp` pour les titres), espacement généreux entre les cartes (`12.dp` à `16.dp`) et marges latérales constantes (`16.dp`).
2. **Hiérarchie visuelle nette :** Séparer clairement les 4 zones de l'écran du plan : *(1) En-tête & période → (2) Recommandations du nutritionniste → (3) Sélecteur de jour + totaux du jour → (4) Cartes des repas*.
3. **Navigation à une main :** Onglets des jours facilement atteignables, possibilité de rafraîchir par *Pull-to-Refresh* (`SwipeRefresh` / `PullToRefreshBox`), bouton retour standard en haut à gauche.
4. **Accessibilité :** Contrastes élevés sur tous les textes, `contentDescription` sur toutes les icônes, zones tactiles d'au moins `48.dp × 48.dp`.

---

## 6. Modèle de données et base de données Web existante

La base de données MySQL se nomme `projetIntegration`. Voici les tables et relations exactes issues des entités JPA du backend (`src/main/java/.../Entity/`) qui interviennent dans le plan nutritionnel :

### 6.1 Schéma des relations (ERD module nutrition)

```
┌─────────────────┐         ┌──────────────────────┐         ┌─────────────────┐
│  professionnel  │1       N│  plan_nutritionnel   │N       1│     client      │
│─────────────────│────────▶│──────────────────────│◀────────│─────────────────│
│ id (PK)         │         │ id (PK)              │         │ id (PK)         │
│ nom, prenom     │         │ nutritionniste_id(FK)│         │ nom, prenom     │
│ type            │         │ client_id (FK)       │         │ email, objectif │
└─────────────────┘         │ objectif_id (FK)─────┼────┐    └─────────────────┘
                            │ titre                │    │
                            │ date_debut, date_fin │    │    ┌─────────────────┐
                            │ kcal_cible           │    └───▶│    objectif     │
                            │ proteines_cible      │         │─────────────────│
                            │ glucides_cible       │         │ id (PK)         │
                            │ lipides_cible        │         │ code, nom_fr    │
                            │ notes (TEXT)         │         └─────────────────┘
                            │ date_creation        │
                            └──────────┬───────────┘
                                       │ 1
                                       │
                                       │ N
                            ┌──────────▼───────────┐
                            │      plan_repas      │
                            │──────────────────────│
                            │ id (PK)              │
                            │ plan_id (FK)         │
                            │ plat_id (FK)─────────┼────┐
                            │ jour (1..7)          │    │
                            │ type_repas (ENUM)    │    │
                            │ nb_portions          │    │
                            └──────────────────────┘    │
                                                        ▼
┌─────────────────┐         ┌──────────────────────┐    ┌─────────────────┐
│     aliment     │1       N│     plat_aliment     │N  1│      plat       │
│─────────────────│◀────────│──────────────────────│◀───│─────────────────│
│ id (PK)         │         │ id (PK)              │    │ id (PK)         │
│ nom_fr, nom_ar  │         │ plat_id (FK)         │    │ nom_fr, nom_ar  │
│ categorie_id(FK)│         │ aliment_id (FK)      │    │ description     │
│ kcal_100g       │         │ quantite_g           │    │ instructions    │
│ proteines_100g  │         └──────────────────────┘    │ type_repas      │
│ glucides_100g   │                                     │ kcal_portion    │
│ lipides_100g    │         ┌──────────────────────┐    │ proteines_port. │
│ fibres_100g     │         │     unite_mesure     │    │ glucides_port.  │
│ image_url       │         │──────────────────────│    │ lipides_port.   │
└────────┬────────┘         │ aliment_id (FK)      │    │ fibres_portion  │
         └─────────────────▶│ libelle, equivalent_g│    └────────┬────────┘
          1                N└──────────────────────┘             │ 1
                                                                 ▼ N
                                                        ┌─────────────────┐
                                                        │   plat_image    │
                                                        │  ──▶ media(url) │
                                                        └─────────────────┘
```

### 6.2 Détail des tables et colonnes utiles

#### Table `plan_nutritionnel` (`PlanNutritionnel.java`)
| Colonne SQL | Type | Nullable | Description |
|---|---|---|---|
| `id` | `INT` (PK) | Non | Identifiant unique du plan |
| `nutritionniste_id` | `INT` (FK → `professionnel.id`) | Non | Nutritionniste auteur du plan |
| `client_id` | `INT` (FK → `client.id`) | Non | Client bénéficiaire du plan |
| `objectif_id` | `INT` (FK → `objectif.id`) | Non | Objectif nutritionnel lié au plan |
| `titre` | `VARCHAR(150)` | Oui | Titre du plan (ex. `Plan — Mohamed Ben Ali`) |
| `date_debut` | `DATE` | Non | Date de début de validité (`YYYY-MM-DD`) |
| `date_fin` | `DATE` | Oui | Date de fin de validité (`YYYY-MM-DD`) |
| `kcal_cible` | `INT` | Oui | Objectif calorique journalier |
| `proteines_cible` | `DECIMAL` | Oui | Objectif protéines (g/jour) |
| `glucides_cible` | `DECIMAL` | Oui | Objectif glucides (g/jour) |
| `lipides_cible` | `DECIMAL` | Oui | Objectif lipides (g/jour) |
| `notes` | `TEXT` | Oui | **Recommandations libres du nutritionniste** |
| `date_creation` | `DATETIME` | Non | Date/heure de création (sert à sélectionner le plan le plus récent) |

#### Table `plan_repas` (`PlanRepas.java`)
| Colonne SQL | Type | Nullable | Description |
|---|---|---|---|
| `id` | `INT` (PK) | Non | Identifiant de l'assignation |
| `plan_id` | `INT` (FK → `plan_nutritionnel.id`) | Non | Plan parent |
| `plat_id` | `INT` (FK → `plat.id`) | Non | Plat assigné au créneau |
| `jour` | `INT` | Non | Jour de la semaine : **`1` = Lundi … `7` = Dimanche** |
| `type_repas` | `ENUM` | Non | **`PETIT_DEJEUNER`**, **`DEJEUNER`**, **`DINER`**, **`COLLATION`** |
| `nb_portions` | `DECIMAL` | Non | Multiplicateur de portion (défaut : `1`) |

#### Table `plat` (`Plat.java`)
| Colonne SQL | Type | Description |
|---|---|---|
| `id` | `INT` (PK) | Identifiant du plat |
| `nom_fr`, `nom_ar` | `VARCHAR(150)` | Nom du plat (français / arabe) |
| `description`, `instructions` | `TEXT` | Description et instructions de préparation |
| `type_repas` | `ENUM` | `PETIT_DEJEUNER`, `DEJEUNER`, `DINER`, `COLLATION` |
| `kcal_portion`, `proteines_portion`, `glucides_portion`, `lipides_portion`, `fibres_portion` | `DECIMAL` | Macros pré-calculées pour **1 portion** (mises à jour par `Plat.recalculerMacros()`) |
| `actif` | `BOOLEAN` | `true` si actif |

#### Tables `plat_aliment` (`PlatAliment.java`), `aliment` (`Aliment.java`) & `unite_mesure` (`UniteMesure.java`)
| Table | Colonnes clés | Rôle |
|---|---|---|
| `plat_aliment` | `plat_id`, `aliment_id`, `quantite_g` | Associe chaque aliment au plat avec sa **quantité en grammes pour 1 portion** |
| `aliment` | `id`, `nom_fr`, `nom_ar`, `categorie_id`, `kcal_100g`, `proteines_100g`, `glucides_100g`, `lipides_100g`, `fibres_100g`, `image_url` | Valeurs nutritionnelles de référence **pour 100 g** |
| `categorie_aliment` | `id`, `nom_fr`, `nom_ar` | Catégorie de l'aliment (Viandes, Légumes, etc.) |
| `unite_mesure` | `id`, `aliment_id`, `libelle`, `equivalent_g` | Équivalences pratiques (ex. `1 louche = 150 g`) |
| `plat_image` & `media` | `plat_id`, `media_id`, `est_principale`, `ordre`, `url` | Photos éventuelles associées au plat |

#### Table `suivi_client` (`SuiviClient.java`)
- Relie un `professionnel` au `client` avec un `statut` (`EN_ATTENTE`, `ACTIF`, `TERMINE`, `REFUSE`). Un client peut donc avoir un nutritionniste (et éventuellement un coach sportif).

---

## 7. Intégration API REST & Contrat Backend → Android

### 7.1 Configuration réseau et authentification par session
- **URL de base :**
  - Émulateur Android : `http://10.0.2.2:8081`
  - Appareil physique (même réseau Wi-Fi) : `http://<IP_LAN_SERVEUR>:8081`
- **Mécanisme d'authentification :** Session HTTP Spring (`HttpSession`) via le cookie **`JSESSIONID`**.
  - Côté Android, utiliser un singleton `OkHttpClient` muni d'un `CookieJar` qui conserve `JSESSIONID` après `POST /api/auth/login` ou `POST /api/auth/google`.
- **Format des échanges :** `application/json`, dates au format ISO-8601 (`YYYY-MM-DD` pour `dateDebut`/`dateFin`, `YYYY-MM-DDTHH:mm:ss` pour `dateCreation`).

### 7.2 Endpoints déjà existants dans le backend

#### 1. Authentification & Profil client (consommables directement par Android)
| Action | Méthode & URL | Contrôleur | Session requise | Données retournées utiles |
|---|---|---|---|---|
| Connexion email/mdp | `POST /api/auth/login` | `AuthController` | Non (crée `clientId`) | `id`, `nom`, `prenom`, `email`, `objectif`, `emailVerifie` |
| Connexion Google | `POST /api/auth/google` | `AuthController` | Non (crée `clientId`) | `id`, `nom`, `prenom`, `email`, `objectif`, `emailVerifie`, `nouveau` |
| Consulter profil | `GET /api/clients/profil` | `ClientController` | Oui (`clientId`) | `nom`, `prenom`, `email`, `dateNaissance`, `age`, `poids`, `taille`, `sexe`, `objectif` |

#### 2. État actuel des endpoints Nutrition côté Backend (`NutritionController.java`)
L'analyse du backend montre que la planification nutritionnelle dispose actuellement des endpoints suivants dans `NutritionController` (`@RequestMapping("/api/pro")`) :
- `GET /api/pro/clients/{clientId}/plan` → retourne le dernier `PlanNutritionnel` du client (`planRepository.findLatestByClientId(clientId)`), mais **vérifie `session.getAttribute("proId")`** (réservé au professionnel Web).
- `POST /api/pro/clients/{clientId}/plan` → enregistre/remplace le plan depuis React (`PlanNutritionnel.jsx`), également réservé à `proId`.
- `GET /api/pro/plats/{id}` → retourne un plat et la liste de ses ingrédients (`alimentId`, `nom`, `quantiteG`, `kcal`, `proteines`, `glucides`, `lipides`), également réservé à `proId`.

> ⚠️ **Point d'attention critique pour l'intégration :**
> Dans `ClientController.java`, l'endpoint client pour les séances sportives existe déjà (`GET /api/clients/seances`, protégé par `session.getAttribute("clientId")`), **mais l'endpoint client équivalent pour le plan nutritionnel n'est pas encore exposé dans `ClientController.java`**.
> 
> Un client connecté sur mobile (`clientId` en session, sans `proId`) recevra **`401 Unauthorized`** s'il appelle `/api/pro/clients/{clientId}/plan`. Il faut donc impérativement utiliser un endpoint dédié côté client (`GET /api/clients/plan`) dans `ClientController` (sur le même modèle que `GET /api/clients/seances`).

---

### 7.3 Contrat de l'endpoint Client à consommer : `GET /api/clients/plan`

Cet endpoint côté backend (`ClientController.java`) lit `Integer clientId = (Integer) session.getAttribute("clientId")`, appelle `planRepository.findLatestByClientId(clientId)` (déjà implémenté dans `PlanNutritionnelRepository.java`), et retourne les données réelles du plan ainsi que les aliments et quantités de chaque plat (via `Plat.getIngredients()` → `PlatAliment` → `Aliment`).

#### Requête
```http
GET /api/clients/plan
Cookie: JSESSIONID=...
```

#### Réponse `200 OK` — Cas nominal (un plan est attribué)
Structure alignée sur `NutritionController.getPlan(...)` et enrichie avec les champs existants en base (`notes`, cibles, nutritionniste, objectif, aliments et quantités `plat_aliment`) :

```json
{
  "id": 12,
  "titre": "Plan — Mohamed Ben Ali",
  "dateDebut": "2026-11-10",
  "dateFin": "2026-11-16",
  "kcalCible": 2000,
  "proteinesCible": 140.00,
  "glucidesCible": 210.00,
  "lipidesCible": 65.00,
  "notes": "Boire au moins 2 L d'eau par jour. Privilégier la cuisson vapeur et éviter les boissons sucrées.",
  "dateCreation": "2026-11-10T09:15:30",
  "objectif": {
    "code": "perdre_poids",
    "nomFr": "Perdre du poids"
  },
  "nutritionniste": {
    "id": 3,
    "nom": "Ben Ahmed",
    "prenom": "Sarra"
  },
  "repas": [
    {
      "id": 101,
      "jour": 1,
      "typeRepas": "PETIT_DEJEUNER",
      "nbPortions": 1.0,
      "platId": 5,
      "platNom": "Flocons d'avoine aux fruits et amandes",
      "platDescription": "Petit-déjeuner riche en fibres et énergie durable.",
      "platInstructions": "Faire chauffer les flocons dans le lait puis ajouter les fruits et amandes.",
      "kcal": 410.00,
      "proteines": 15.50,
      "glucides": 58.00,
      "lipides": 11.20,
      "fibres": 7.40,
      "aliments": [
        {
          "alimentId": 14,
          "nom": "Flocons d'avoine",
          "quantiteG": 60.00,
          "kcal": 227.40,
          "proteines": 8.10,
          "glucides": 39.60,
          "lipides": 4.20
        },
        {
          "alimentId": 22,
          "nom": "Lait demi-écrémé",
          "quantiteG": 200.00,
          "kcal": 92.00,
          "proteines": 6.40,
          "glucides": 9.60,
          "lipides": 3.00
        }
      ]
    }
  ]
}
```

#### Réponse `200 OK` — Cas où aucun plan n'est attribué (cohérent avec `NutritionController`)
```json
{
  "message": "Aucun plan nutritionnel pour ce client.",
  "plan": null
}
```

> **Note d'implémentation côté Android :** Lors du parsing JSON de `GET /api/clients/plan`, vérifier d'abord si `id` est présent (ou si `repas` est présent et `plan` n'est pas explicitement `null`). Si la réponse contient `"plan": null` (sans `id`), afficher immédiatement l'écran d'état vide (*Aucun plan attribué*).

#### Réponses d'erreur possibles
- `401 Unauthorized` : `{ "message": "Veuillez vous connecter." }` (session absente ou expirée → rediriger vers login).
- `404 Not Found` : `{ "message": "Client introuvable." }`.

> **Remarque concernant la plateforme Web (`PlanNutritionnel.jsx`) :**
> Actuellement, dans `nutrition-fitness-web/src/pages/PlanNutritionnel.jsx`, le formulaire d'enregistrement envoie `kcalCible: null` et ne contient pas encore de champ texte pour `notes` (bien que `NutritionController.sauvegarderPlan()` lise déjà `body.get("notes")` et l'enregistre dans `plan_nutritionnel.notes`). Si un nutritionniste n'a pas saisi de `notes` ou de `kcalCible`, ces champs arrivent à `null` dans le JSON : l'application Android doit donc impérativement gérer `notes == null` et `kcalCible == null` sans erreur.

---

## 8. Modèles Kotlin et implémentation réseau (OkHttp / Retrofit)

### 8.1 Data Classes Kotlin suggérées

```kotlin
data class PlanNutritionnelResponse(
    val id: Int? = null,
    val titre: String? = null,
    val dateDebut: String? = null,          // "YYYY-MM-DD"
    val dateFin: String? = null,            // "YYYY-MM-DD"
    val kcalCible: Int? = null,
    val proteinesCible: Double? = null,
    val glucidesCible: Double? = null,
    val lipidesCible: Double? = null,
    val notes: String? = null,              // Recommandations du nutritionniste
    val dateCreation: String? = null,       // ISO-8601
    val objectif: ObjectifPlanDto? = null,
    val nutritionniste: NutritionnisteDto? = null,
    val repas: List<PlanRepasDto> = emptyList(),
    // Présent uniquement lorsque aucun plan n'existe :
    val message: String? = null,
    val plan: Any? = null
) {
    fun hasPlan(): Boolean = id != null
}

data class ObjectifPlanDto(
    val code: String,
    val nomFr: String
)

data class NutritionnisteDto(
    val id: Int,
    val nom: String,
    val prenom: String
)

data class PlanRepasDto(
    val id: Int,
    val jour: Int,                          // 1 = Lundi ... 7 = Dimanche
    val typeRepas: String,                  // PETIT_DEJEUNER | DEJEUNER | DINER | COLLATION
    val nbPortions: Double = 1.0,
    val platId: Int,
    val platNom: String,
    val platDescription: String? = null,
    val platInstructions: String? = null,
    val kcal: Double = 0.0,                 // Pour 1 portion
    val proteines: Double = 0.0,
    val glucides: Double = 0.0,
    val lipides: Double = 0.0,
    val fibres: Double? = null,
    val aliments: List<PlatAlimentDto> = emptyList()
)

data class PlatAlimentDto(
    val alimentId: Int,
    val nom: String,
    val quantiteG: Double,                  // Quantité en grammes pour 1 portion
    val kcal: Double = 0.0,
    val proteines: Double = 0.0,
    val glucides: Double = 0.0,
    val lipides: Double = 0.0
)
```

### 8.2 Interface Retrofit (réutilisant le `CookieJar` global d'OkHttp)

```kotlin
interface NutritionApiService {

    /**
     * Récupère le plan nutritionnel le plus récent attribué au client connecté.
     * Requiert le cookie de session JSESSIONID obtenu lors du login.
     */
    @GET("api/clients/plan")
    suspend fun getMonPlanNutritionnel(): Response<PlanNutritionnelResponse>
}
```

> **Configuration OkHttp :** Réutiliser exactement le même singleton `OkHttpClient` avec `CookieJar` déjà configuré pour l'authentification (`/api/auth/login`, `/api/auth/google`), le profil (`/api/clients/profil`) et la messagerie (`/api/client/messages/{proId}`).

---

## 9. Règles métier, calculs et critères d'acceptation

### 9.1 Règles de calcul côté mobile
1. **Prise en compte du nombre de portions (`nbPortions`) :**
   - Dans la base, `plat.kcal_portion`, `proteines_portion`, `glucides_portion`, `lipides_portion` et `plat_aliment.quantite_g` sont toujours exprimés pour **1 portion**.
   - L'application doit donc multiplier ces valeurs par `repas.nbPortions` pour afficher les quantités et apports réels :
     - `quantiteReelleG = aliment.quantiteG * repas.nbPortions`
     - `kcalRepas = repas.kcal * repas.nbPortions`
2. **Totaux journaliers :**
   - Pour un jour `J` donné (`1..7`), sommer `kcalRepas`, `proteinesRepas`, `glucidesRepas`, `lipidesRepas` de tous les `repas` ayant `jour == J`.
3. **Correspondance des jours et types de repas :**
   - `jour` : `1` → Lundi, `2` → Mardi, `3` → Mercredi, `4` → Jeudi, `5` → Vendredi, `6` → Samedi, `7` → Dimanche.
   - `typeRepas` :
     - `PETIT_DEJEUNER` → `Petit-déjeuner`
     - `DEJEUNER` → `Déjeuner`
     - `DINER` → `Dîner`
     - `COLLATION` → `Collation`

### 9.2 Checklist d'acceptation pour l'équipe mobile
- [ ] Après connexion (`login` ou `google`), l'accueil affiche exactement **`Bonjour, [Prénom du client] !`** avec le prénom réel du client.
- [ ] Un bouton visible **`Consulter mon plan nutritionnel`** est présent sur l'accueil et navigue vers l'écran du plan.
- [ ] L'écran du plan appelle l'API avec la session `JSESSIONID` active et affiche uniquement des données réelles issues de la base de données (zéro donnée mockée).
- [ ] Les 7 jours de la semaine (`Lundi` à `Dimanche`) sont navigables avec pré-sélection du jour courant.
- [ ] Chaque jour affiche les repas attribués (`Petit-déjeuner`, `Déjeuner`, `Dîner`, et `Collation` le cas échéant) ainsi que les totaux nutritionnels du jour.
- [ ] Chaque plat affiche la liste de ses **aliments** et leurs **quantités** ajustées selon `nbPortions`.
- [ ] Les **recommandations du nutritionniste** (`notes`) sont clairement affichées lorsqu'elles sont renseignées.
- [ ] Si aucun plan n'est attribué (ou `repas` vide), un état vide explicite et soigné s'affiche avec possibilité d'actualiser.
- [ ] Les erreurs réseau et expirations de session (`401`) sont gérées proprement.
- [ ] L'interface respecte les critères de modernité, lisibilité, clarté et simplicité d'utilisation décrits à la section 5.
