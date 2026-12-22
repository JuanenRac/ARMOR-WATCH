<!-- =============================================================================
ARMOR-WATCH
Copyright (C) JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
GPL-3.0-or-later - see LICENSE
============================================================================= -->

<p align="center">
  <img src="images/ARMOR_BANNER.svg" alt="Bannière d'ARMOR-WATCH" width="100%">
</p>

# ⌚ ARMOR-WATCH

<p align="center">
  <a href="README.md">🇺🇸 English</a> |
  <a href="README_spa.md">🇪🇸 Español</a> |
  🇫🇷 <b>Français</b> |
  <a href="README_ita.md">🇮🇹 Italiano</a> |
  <a href="README_deu.md">🇩🇪 Deutsch</a> |
  <a href="README_zho.md">🇨🇳 简体中文</a> |
  <a href="README_jpn.md">🇯🇵 日本語</a> |
  <a href="README_por.md">🇵🇹 Português</a>
</p>

### La montre minimale d'A.R.M.O.R. : avis d'alarme et un toucher pour confirmer une alarme

<p align="center">
  <img src="https://img.shields.io/badge/License-GPL%203.0--or--later-blue.svg" alt="GPL 3.0 ou ultérieure">
  <img src="https://img.shields.io/badge/Wear OS-Kotlin-7f52ff.svg" alt="Wear OS">
  <img src="https://img.shields.io/badge/Tests-225%20passing-2ea44f.svg" alt="Tests">
  <img src="https://img.shields.io/badge/Version-0.0.6-0f6cbd.svg" alt="Version">
  <img src="https://img.shields.io/badge/Maturity-scaffolding-FFB020.svg" alt="Maturité">
</p>

---

**Vérification d'honnêteté - ce qui fonctionne aujourd'hui :** Le contrat des messages, les noyaux Kotlin et Swift et la session de la montre sont testés sur un ordinateur, et l'app Wear OS, l'app Apple Watch et le côté émetteur des apps Android et iPhone se compilent et passent leurs tests en CI ; **rien n'a tourné sur une vraie montre ni un émulateur (seul un jumeau simulé du téléphone, de la liaison et de la montre), et l'app Apple Watch, compilée dans le projet de l'iPhone, n'a jamais été appairée à un vrai iPhone.**

---

## 📋 En un coup d'œil

| | |
|---|---|
| Version | `0.0.6` |
| Maturité | Ébauche |
| Rôle | Le client montre minimal d'A.R.M.O.R. (famille : Clients, parent : ARMOR-ANDROID-CONTROL) |
| Stack | Kotlin (noyau JVM et l'app Wear OS avec Compose, Gradle), Swift (noyau et l'app Apple Watch avec SwiftUI) ; Python 3.11+ pour les vérifications |
| Tests | 225 (96 en Python (`python -m unittest discover -s tests`) et 129 en Kotlin (`./gradlew test`)) |
| Messages | L'interrupteur du relais, une alerte, l'effacement d'une alerte et la confirmation en retour |
| Fonctionne sur | Tout ordinateur avec un JDK 21 (noyau Kotlin) ou un Mac (noyau Swift) ; une montre Wear OS 3+ ou une Apple Watch appairée au téléphone (apps compilées en CI, jamais exécutées) |
| Sur matériel réel | Aucun pour l'instant : seul un jumeau simulé l'a exécuté ; l'essai sur une vraie montre reste à faire |
| Simulation et APK | Le jumeau simulé (`tools/watch_simulation.py`) relie en mémoire le téléphone, la liaison avec pannes et la montre ; l'app Wear OS (`wear/`) et l'app Apple Watch (`watchos/`) vivent dans ce même dépôt, et l'APK de publication de Wear OS est signé hors de GitHub sous le nom `ARMOR-WATCH-release.apk` |
| Licence | GPL-3.0-or-later |

**Aller à :** [Présentation](#-présentation) · [Architecture](#-architecture) · [Sécurité](#-sécurité-et-protection) · [Configuration](#-configuration) · [Démarrage rapide](#-démarrage-rapide) · [Tests](#-tests) · [Dépannage](#-dépannage) · [Structure](#-structure-du-dépôt) · [Liés](#-projets-liés)

## 🚦 État du projet

Chaque ligne est une partie de ce dépôt et le feu dit où elle en est aujourd'hui. Elle est écrite d'après ce que le dépôt peut montrer (tests, compilations, exécutions), pas d'après ce qui est prévu.

🟢 Fait et vérifié · 🟡 Fonctionne, avec des limites connues · 🟠 À moitié fait ou pas encore vérifié · 🔴 Pas fait ou ne fonctionne pas

| Domaine | État | Ce que cela veut dire ici |
|---|---|---|
| Logiciel | 🟡 | Les noyaux Kotlin et Swift lisent et vérifient chaque message et gardent les alertes en mémoire ; l'app Wear OS, l'app Apple Watch et les émetteurs des apps Android et iPhone sont écrits. |
| Tests | 🟡 | 96 tests Python et les tests Kotlin exécutent les mêmes exemples acceptés et refusés du contrat ; les tests Kotlin tournent en CI. |
| Matériel | 🟠 | Aucune vraie montre ni aucun émulateur ne les a exécutées ; un jumeau simulé (`tools/watch_simulation.py`) exécute toute la conversation en mémoire (preuve : simulateur), et l'essai sur une vraie montre reste à faire. |
| Documentation | 🟡 | Huit langues, les notes du protocole et le contrat sont écrits et à jour. |

## 🎯 Présentation

* **Une montre minimale, pas une seconde app.** ARMOR-ANDROID-CONTROL et ARMOR-IOS-CONTROL restent le client complet ; la montre montre seulement les alarmes et avis que le téléphone choisit d'envoyer et laisse confirmer une alarme d'un toucher.
* **Seul le téléphone parle à ARMOR-SERVER.** La montre ne détient ni session, ni mot de passe, ni clé, et ne garde rien sur la montre : ce qu'elle montre est en mémoire et s'oublie à la fermeture de l'app.
* **Désactivé par défaut.** Rien n'arrive sur la montre tant que la personne n'active pas l'option des alertes de la montre dans l'app du téléphone ; tant que le téléphone ne le dit pas, la montre jette toute alerte reçue.
* **Quatre petits messages** (`relay`, `alert`, `alert_clear`, `alert_ack`) avec limites et exemples acceptés et refusés dans `docs/watch_alert_contract.json` ; le téléphone écrit les textes dans la langue de la personne, la montre n'a rien à traduire.
* **Elle avertit des événements du mode maintenance des batteries, avec une notification à elle, et de rien d'autre :** une session ouverte, fermée ou annulée, une question du nœud qui attend une réponse, le temps d'une session dépassé, un groupe qui ne lit plus, un ordre refusé et une coupure dans la chaîne d'un groupe arrivent au téléphone comme des alertes ordinaires (leur identifiant commence par `svc-`) et l'app Wear OS lève une notification pour chacun, même écran fermé et sans son : une vibration douce pour chaque événement, plus forte pour les questions et le temps dépassé, la plus forte pour une coupure dans la chaîne, chacun sur son propre canal ; l'autorisation de notifier est demandée une fois à partir de Wear OS 13. Un tel événement ne propose jamais de confirmer et rien ne revient au téléphone. Toute autre alerte n'est affichée sur l'écran que tant que l'app est ouverte et à portée (ce qui vibre alors au poignet est le système qui reprend la notification du téléphone) ; app fermée ou hors de portée, rien n'est affiché, et une alerte non livrée en direct n'est pas gardée pour plus tard. Testé en mémoire, jamais lancé sur une montre.
* **L'app de l'Apple Watch avertit des mêmes événements, avec une notification à elle (pas encore compilée : en attente d'un Mac) :** le cœur Swift les reconnaît au `svc-` au début de leur identifiant et la force de chacun à sa gravité ; l'app lève une notification locale sans son, avec un, deux ou trois tapotements au poignet, et un événement du mode ne propose jamais de confirmer, quoi que dise le message. Testé sur un ordinateur ; rien n'a été compilé ni porté sur une Apple Watch.

## 🧩 Rôle dans A.R.M.O.R.

ARMOR-WATCH est le bout du poignet des apps du téléphone. [ARMOR-ANDROID-CONTROL](https://github.com/JuanenRac/ARMOR-ANDROID-CONTROL) et [ARMOR-IOS-CONTROL](https://github.com/JuanenRac/ARMOR-IOS-CONTROL) gardent la session avec [ARMOR-SERVER](https://github.com/JuanenRac/ARMOR-SERVER) ; la montre reçoit une courte alerte du téléphone et renvoie l'identifiant d'une alarme confirmée par la personne, que le téléphone vérifie et exécute.

## 🏛️ Architecture

<p align="center">
  <img src="images/architecture.svg" alt="ARMOR-WATCH architecture: the person, the Kotlin core and its contract, the phone app and the server" width="100%">
</p>

## 🔒 Sécurité et protection

| Menace | Défense |
|---|---|
| Une montre qui montre encore des alertes après désactivation de l'option | Le téléphone envoie `relay` avec `enabled: false` et la montre oublie ce qu'elle montrait ; la boîte démarre désactivée |
| Un message falsifié ou mal formé | Chaque message est vérifié contre le contrat (type, version, limites, types exacts) et celui qui échoue est jeté sans erreur ; rien de plus de 4096 caractères n'est lu |
| Une montre volée avec une session dedans | Il n'y en a pas : la montre ne détient ni session, ni mot de passe, ni clé et n'écrit rien dans le stockage |
| Une confirmation envoyée deux fois ou pour une alarme absente | La confirmation part une fois par alerte, seulement pour une alerte qui la demande et n'a pas expiré ; le téléphone ignore un identifiant inconnu |
| L'alarme d'un PIN de contrainte affichée au poignet | Le téléphone ne l'envoie jamais (comme la bannière des apps du téléphone ne l'affiche jamais) |

## ⚙️ Configuration

| Réglage | Par défaut | Ce qu'il fait |
|---|---|---|
| `titleMax`, `textMax` | 60, 160 | Titre et texte les plus longs d'une alerte, en caractères |
| `ttlSeconds` | 5 - 600 | Combien de temps une alerte reste avant de disparaître d'elle-même |
| `pendingMax` | 8 | Alertes gardées à la fois ; une critique n'est jamais jetée pour une moindre |
| `rawMax` | 4096 | Un message plus long n'est pas lu |
| `relay.enabled` | false | Fixé par le téléphone ; la montre ne montre rien tant qu'il n'est pas vrai |
| `bindSender` | false | Wear OS uniquement ; réglé depuis l'app. Activé, la montre n'écoute que le téléphone qui a activé les alertes, jusqu'à leur arrêt ; désactivé, tout téléphone à portée peut envoyer |

## 🚀 Démarrage rapide

**Prérequis :** Python 3.11+ pour les vérifications ; un JDK 21 pour le noyau Kotlin (le wrapper Gradle télécharge Gradle lui-même).

```powershell
python tools/watch_contract.py                  # the examples of the contract in Python
python -m unittest discover -s tests            # the contract, the Kotlin constants and the protocol notes
./gradlew test                                  # the Kotlin core (WatchProtocol and AlertInbox)
```

Voir les [notes du protocole](docs/PROTOCOL.md) pour les messages et ce que fait chaque côté.

## 🧪 Tests

```powershell
python -m unittest discover -s tests
./gradlew test
python -I tools/armor_ci_validate.py
```

| Fichier de tests | Tests | Ce qu'il couvre |
|---|---|---|
| `test_watch_contract.py` | 13 | Chaque exemple du contrat, les limites, les constantes Kotlin et les notes du protocole |
| `test_watch_simulation.py` | 16 | La conversation simulée du téléphone et de la montre avec des pannes sur la liaison, avec les mêmes scénarios qu'en Kotlin |
| `WatchProtocolTest.kt` | 6 | Les mêmes exemples contre le lecteur Kotlin, les limites et la confirmation |
| `AlertInboxTest.kt` | 10 | Désactivé par défaut, ordre, remplacement, expiration, effacement, une seule confirmation, la limite de huit |
| `WatchSessionTest.kt` | 11 | La conversation de la montre avec un téléphone qui n'existe qu'en mémoire |
| `SimulatedPairTest.kt` | 14 | Téléphone, liaison et montre simulés avec des pannes voulues, sur une horloge que le test fait avancer |
| `WatchRuntimeTest.kt` | 5 | La session partagée de l'app Wear OS, le chemin des alertes et le bouton |
| `ArmorWatchCoreTests.swift` | 18 | Le cœur Swift de l'app Apple Watch face aux mêmes exemples du contrat |

Les tests Kotlin tournent en CI ; aucun test n'a tourné sur une montre ni sur un émulateur. Le jumeau simulé (`tools/watch_simulation.py`) exécute toute la conversation en mémoire, avec des pannes sur la liaison.

## 🩺 Dépannage

| Vous voyez | Parce que | Faites |
|---|---|---|
| Rien n'apparaît sur la montre | L'option des alertes de la montre est désactivée dans l'app du téléphone, ou le téléphone n'a pas envoyé `relay` avec `enabled: true` | Active l'option dans l'app du téléphone |
| Une alerte disparaît d'elle-même | Son `ttlSeconds` est écoulé ou le téléphone l'a effacée | Relance-la depuis le téléphone |
| La confirmation ne fait rien | L'alerte n'en demande pas, elle a expiré ou a déjà été confirmée une fois | Confirme l'alarme dans l'app du téléphone |

## 📂 Structure du dépôt

<p align="center">
  <img src="images/repository-structure.svg" alt="Structure du dépôt de ARMOR-WATCH" width="100%">
</p>

<details>
<summary>Version texte de l'arborescence</summary>

```text
ARMOR-WATCH/
├── src/
│   ├── main/                               WatchProtocol (les messages et leurs contrôles) et AlertInbox (les alertes à l'écran)
│   └── test/                               les mêmes exemples que le contrat et les règles de la boîte
├── wear/
│   ├── src/                                l'écran, le service Data Layer et le runtime
│   └── build.gradle.kts                    la compilation de l'app (seulement avec -ParmorWear)
├── watchos/
│   ├── Sources/                            le noyau Swift : messages, boîte, session
│   └── App/                                l'écran et WatchConnectivity
├── tests/                                  le contrat vérifié en Python
├── docs/                                   le contrat et le protocole
├── tools/                                  contrôles et contrat
├── gradle/                                 wrapper Gradle
├── .github/                                workflow CI et modèles d'issues et de pull requests
├── images/                                 bannière, icône et les deux images du README
├── armor.project.json                      manifeste : version, rôle, maturité, commande de build
├── CHANGELOG.md                            ce qui a changé à chaque version
├── SECURITY.md SUPPORT.md LICENSE          politique de sécurité, support et licence
├── CONTRIBUTING.md CODE_OF_CONDUCT.md      comment contribuer et le code de conduite
├── build.gradle.kts settings.gradle.kts    le build Kotlin
├── gradle.properties gradlew gradlew.bat   réglages Gradle et scripts du wrapper
└── .gitattributes .gitignore               réglages de Git
```

</details>

## 🗺️ Feuille de route et limites connues

**Limites connues aujourd'hui**

* L'app Wear OS (`wear/`, compilée avec `-ParmorWear`), l'app Apple Watch (`watchos/`, compilée seulement sur un Mac) et les émetteurs d'ARMOR-ANDROID-CONTROL et d'ARMOR-IOS-CONTROL (désactivés par défaut) se compilent et passent leurs tests en CI, mais rien n'a tourné sur une vraie montre, un émulateur ou un simulateur.
* L'app Apple Watch est compilée dans le projet de l'iPhone (intégrée à ARMOR-IOS-CONTROL et compilée pour le simulateur en CI), mais l'appairage des deux reste à essayer sur de vrais appareils ; un iPhone ne s'appaire pas avec une montre Wear OS ni un téléphone Android avec une Apple Watch.
* Le contrat est conservé ici ; le noyau Kotlin, le noyau Swift et les apps du téléphone exécutent les mêmes exemples.

**Ensuite**

* Le prouver sur une vraie montre de chaque type : l'appairer, activer l'option, lancer une alarme d'essai, la voir sur la montre, la confirmer d'un toucher et voir la confirmation dans ARMOR-SERVER ; puis désactiver l'option et voir l'alerte disparaître.

## 🌍 Langues

Le README et les textes existent en anglais, espagnol, français, italien, allemand, chinois, japonais et portugais européen.

## 🔗 Projets liés

**A.R.M.O.R.** (Autonomous Radar & Multimodal Observation Range) est un système de sécurité périmétrique composé de dépôts indépendants. Chacun a sa propre version, ses propres tests et son propre README ; voici la famille :

* **[ARMOR-COMMON](https://github.com/JuanenRac/ARMOR-COMMON)** - Contrats de messages, validateurs, vecteurs de conformité et types générés
* **[ARMOR-NODE-RADAR](https://github.com/JuanenRac/ARMOR-NODE-RADAR)** - Firmware du nœud de terrain pour ESP32-S3 avec trois radars et son propre panneau web
* **[ARMOR-NODE-SOLAR](https://github.com/JuanenRac/ARMOR-NODE-SOLAR)** - Protocoles des onduleurs et batteries solaires et messages d'un nœud passerelle
* **[ARMOR-NODE-ELECTRICAL](https://github.com/JuanenRac/ARMOR-NODE-ELECTRICAL)** - Nœud électrique : compteurs, le message des mesures du réseau et les règles de commutation
* **[ARMOR-NODE-ALARM](https://github.com/JuanenRac/ARMOR-NODE-ALARM)** - Nœud et centrale d'alarme : zones, armement, temporisations, sirène et PIN, avec ou sans le serveur
* **[ARMOR-NODE-HMI](https://github.com/JuanenRac/ARMOR-NODE-HMI)** - Panneau tactile : l'état du système sur un écran mural, armer et acquitter, et la maison de l'assistant vocal
* **[ARMOR-NODE-SOLAR-HMI](https://github.com/JuanenRac/ARMOR-NODE-SOLAR-HMI)** - Écran tactile solaire : les batteries et les onduleurs tels qu'ARMOR-SERVER les connaît (tourne sur sa vraie carte ; la mise à jour par le réseau n'y a pas été essayée)
* **[ARMOR-NETWORK](https://github.com/JuanenRac/ARMOR-NETWORK)** - Le réseau local : ses appareils, internet et ce qui change
* **[ARMOR-SERVER](https://github.com/JuanenRac/ARMOR-SERVER)** - Coordinateur central : télémétrie, alarmes, appareils, relevés solaires et caméras
* **[ARMOR-STUDIO](https://github.com/JuanenRac/ARMOR-STUDIO)** - Console web : caméras, radar, alarmes, énergie solaire et concepteur de site 2D/3D
* **[ARMOR-ANDROID-CONTROL](https://github.com/JuanenRac/ARMOR-ANDROID-CONTROL)** - Client Android de l'opérateur avec radar 2D/3D en direct
* **[ARMOR-IOS-CONTROL](https://github.com/JuanenRac/ARMOR-IOS-CONTROL)** - Client opérateur iPhone
* **ARMOR-WATCH** (ce dépôt) - Client montre minimal : avis d'alarme et confirmation d'alarme
* **[ARMOR-SERVER-AI](https://github.com/JuanenRac/ARMOR-SERVER-AI)** - Politique d'inférence visuelle qui explique ses décisions et n'agit jamais
* **[ARMOR-VISION](https://github.com/JuanenRac/ARMOR-VISION)** - Zones de caméra, masques et règles de détection pour la Jetson Orin NX
* **[ARMOR-VOICE-AI](https://github.com/JuanenRac/ARMOR-VOICE-AI)** - Intentions vocales hors ligne avec une confirmation impossible à falsifier
* **[ARMOR-HARDWARE](https://github.com/JuanenRac/ARMOR-HARDWARE)** - Boîtiers, électronique et matrice d'acceptation sur banc
* **[ARMOR-DEVOPS](https://github.com/JuanenRac/ARMOR-DEVOPS)** - Déploiement, banc d'essai CM5, sauvegarde et TLS
* **[ARMOR-SIMULATOR](https://github.com/JuanenRac/ARMOR-SIMULATOR)** - Simulateur de télémétrie hors ligne avec des pannes reproductibles
* **[ARMOR-UPDATER](https://github.com/JuanenRac/ARMOR-UPDATER)** - Détecte, installe et met à jour les propres dépôts de l'écosystème
* **[ARMOR-DOCS](https://github.com/JuanenRac/ARMOR-DOCS)** - Architecture, base de sécurité et matrice des capacités

## 📚 Documentation

* [Notes du protocole](docs/PROTOCOL.md) : comment le téléphone et la montre se parlent
* [Contrat des messages](docs/watch_alert_contract.json) : les messages, les limites et les exemples acceptés et refusés
* [Matrice des capacités : ce qui est prouvé et ce qui ne l'est pas](https://github.com/JuanenRac/ARMOR-DOCS/blob/main/docs/CAPABILITY_MATRIX.md)
* [Catalogue des projets : versions et dépendances entre les dépôts](https://github.com/JuanenRac/ARMOR-DOCS/blob/main/docs/PROJECT_CATALOG.md)
* [Historique des modifications de ce dépôt](CHANGELOG.md)

## 🤝 Contribuer et communauté

* Avant une pull request, lance `python -m unittest discover -s tests` et `python -I tools/armor_ci_validate.py` : cela doit passer. Voir [CONTRIBUTING.md](CONTRIBUTING.md) et le [code de conduite](CODE_OF_CONDUCT.md).
* Le README existe en huit langues et est généré à partir des sources d'ARMOR-DOCS : une modification du texte se fait là-bas.
* Une modification d'un message entre composants commence dans ARMOR-COMMON.
* Ne décrivez pas comme fonctionnant sur une carte ce qui a seulement été compilé.
* Signalez une vulnérabilité en privé : [SECURITY.md](SECURITY.md). Questions, idées et rapports : electrohobby3d@gmail.com ([SUPPORT.md](SUPPORT.md)).

## 👤 AUTEUR

**JuanenRac (Electro Hobby 3D)** · electrohobby3d@gmail.com

## 📜 LICENCE

GPL-3.0-or-later - voir [LICENSE](LICENSE).
