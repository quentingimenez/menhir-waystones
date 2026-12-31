# Minecraft 26.1 à 26.4 : plan de réalisation

> **Statut au 2026-12-31 : reporté par l'utilisateur, rien n'est commencé.** Un jar par version est choisi ; le plan lui-même n'est pas
> encore validé. À la reprise : le faire valider (dont 26.4.1 et 26.1.2 au minimum, 1.2.0, Horizon sur 26.4 seulement), demander qui le
> réalise (la session ou des sous-agents), puis vérifier si `main` a bougé depuis 81c5f73 et si Minecraft, Fabric API, Polymer ou sgui
> ont des versions plus récentes que le tableau.

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** publier un jar de Menhir testé pour chacune des lignes 26.1, 26.2, 26.3 et 26.4 de Minecraft.

**Architecture:** une branche, un code commun. `-Pminecraft_line=<ligne>` choisit un fichier `versions/<ligne>.properties` et, pour chaque
date de rupture, un dossier `before-*` ou `since-*` qui a les mêmes classes des deux côtés.

**Tech Stack:** Java 25, Gradle, Fabric Loom 1.19, Polymer, sgui, GitHub Actions, Python 3.

**Spec:** `docs/superpowers/specs/2026-12-30-minecraft-versions-design.md`

## Global Constraints

- Branche `feat/minecraft-versions` depuis `main`. **Aucun commit ni push sans demande de l'utilisateur** : chaque tâche finit par une
  relecture du diff, pas par un commit.
- Compiler et tester dans Coder : `projet run "./gradlew --no-daemon verify -Pminecraft_line=<ligne>"`. Les quatre lignes en même
  temps : `--copy mc261`, `mc262`, `mc263`, `mc264`, lancées à 4 secondes d'écart.
- `contracts.md` du skill `waystones` ne change pas : sauvegarde, identifiants, configuration, commandes, recettes.
- Aucun test retiré, sauté ou affaibli sur une ligne : 206 tests en jeu partout, plus ceux de ce plan.
- Code, commentaires et noms en anglais. Petites classes, pas de code mort, pas de copie.
- Chaque nouveau test est vu rouge, puis saboté (casser le produit, pas le test).

| Clé | 26.1 | 26.2 | 26.3 | 26.4 |
|---|---|---|---|---|
| `minecraft_version` | 26.1.2 | 26.2 | 26.3 | 26.4.1 |
| `minecraft_range` | `>=26.1.2 <26.2-` | `>=26.2 <26.3-` | `>=26.3 <26.4-` | `>=26.4.1 <26.5-` |
| `fabric_api_version` | 0.155.5+26.1.2 | 0.161.2+26.2 | 0.170.0+26.3 | 0.170.1+26.4.1 |
| `polymer_version` | 0.16.5+26.1.2 | 0.17.5+26.2 | 0.18.8+26.3 | 0.19.1+26.4.1 |
| `sgui_version` | 2.0.0+26.1 | 2.1.0+26.2 | 2.2.1+26.3 | 2.3.0+26.4 |
| `server_translations_version` | 3.0.3+26.1 | 3.1.0+26.2 | 3.2.0+26.3 | 3.2.0+26.3 |
| `generated_data` | src/generated/26.1 | src/generated/26.2 | src/main/generated | src/main/generated |

## Review Focus

- Clic droit maintenu devant une pierre en 26.1 ou 26.2 : la pierre ne se mine pas (tâche 3).
- Pierre cassée avec les données d'une autre version : un seul objet tombe, et la recette s'affiche (tâche 4).
- Jar posé sur la mauvaise ligne : Fabric refuse au démarrage en nommant Minecraft, pas de plantage en jeu (tâche 1).
- Serveur qui passe de 26.1 à 26.4 : les pierres, noms et favoris restent (tâche 4).
- Arrivée de l'End sur un terrain plein : le test ne dépend plus du monde tiré au hasard (tâche 2).

---

### Task 1: Choisir la ligne de Minecraft

**Files:**
- Create: `versions/26.1.properties`, `versions/26.2.properties`, `versions/26.3.properties`, `versions/26.4.properties`, `gradle/versions.gradle`
- Modify: `gradle.properties`, `build.gradle`, `src/main/resources/fabric.mod.json`
- Test: `src/test/java/io/github/quentingimenez/menhir/VersionRangeTest.java`

**Interfaces:**
- Produces: propriété `minecraft_line` (défaut `26.4`) ; les clés du tableau ci-dessus en propriétés du projet ; les dossiers
  `src/versions/{before,since}-<date>/{main,gametest}/java` ajoutés aux source sets `main` et `gametest` ; les propriétés système
  `menhir.generated`, `menhir.range`, `menhir.line` pour les tests unitaires.

- [ ] **Step 1: Écrire `VersionRangeTest`**, avec `VersionPredicate.parse` de Fabric Loader sur la plage lue dans `menhir.range` :

```java
// The line itself is accepted, the next one is not, previews included
assertTrue(range.test(Version.parse(System.getProperty("menhir.minecraft"))));
assertFalse(range.test(Version.parse(nextLine)));                 // "26.4" -> "26.5"
assertFalse(range.test(Version.parse(nextLine + "-alpha.1")));
assertFalse(range.test(Version.parse(previousLine)));             // "26.4" -> "26.3"
```

- [ ] **Step 2: Le voir échouer** : `projet run "./gradlew --no-daemon test --tests '*VersionRangeTest'"`. Attendu : FAIL, propriété absente.
- [ ] **Step 3: Créer les quatre fichiers** avec les valeurs du tableau, et retirer ces clés de `gradle.properties`, qui garde
  `minecraft_line=26.4`, `loader_version`, `floodgate_version` et les clés du mod.
- [ ] **Step 4: Écrire `gradle/versions.gradle`**, appliqué en haut de `build.gradle` avant tout usage des versions. Il charge le fichier de la ligne
  sans écraser une clé de `gradle.startParameter.projectProperties`, échoue avec la liste des lignes si le fichier manque, et
  expose `versionFolders(String sourceSet)` : pour chaque date de `['26.2', '26.3', '26.4']`, `since` si la ligne est égale ou plus
  récente, sinon `before`. Comparer les nombres, pas les textes (`26.10` vient après `26.4`).
- [ ] **Step 5: Brancher** : source sets, `minecraft_range` dans `processResources` et dans `depends.minecraft` de `fabric.mod.json`, propriétés
  système de `test`. Le nom du jar reste `menhir-waystones-<mod>+mc<minecraft_version>.jar`.
- [ ] **Step 6: Vérifier** : `verify` vert en 26.4, 206 tests en jeu ; avec `-Pminecraft_line=26.9`, échec qui cite `26.1, 26.2, 26.3, 26.4`.

### Task 2: Rendre les tests indépendants du monde et de la version

**Files:**
- Modify: `src/gametest/.../MultiplayerGameTest.java`, `Fixtures.java`, `RegistryGameTest.java`

**Interfaces:**
- Produces: `Fixtures.survivor` donne aussi `PacketContext.REGISTRY_ACCESS` à la connexion, comme une vraie.

- [ ] **Step 1: Reproduire** : dans `nothingIsPlacedOnTheArrivalOfTheEnd`, poser `Blocks.END_STONE` à chaque position avant l'appel. Attendu : FAIL
  `messages at BlockPos{x=100, y=46, z=0}`.
- [ ] **Step 2: Corriger le test** : `placementMessages` vide la case (`level.removeBlock(pos, false)`) avant de poser. Attendu : PASS.
- [ ] **Step 3: Compléter `Fixtures.survivor`** avec `REGISTRY_ACCESS` (même conversion en `PacketContext.Key` que `GAME_PROFILE`), et remplacer
  `PacketContext.get()` de `itemsTellTheirNameToThePlayers` par le contexte d'un `survivor`.
- [ ] **Step 4: Vérifier** : `verify` vert en 26.4. Sabotage : `isEndPlatform` renvoie `false`, le test de l'End échoue.

### Task 3: Séparer ce qui change, une date à la fois

**Files:**
- Create: les classes ci-dessous, en deux exemplaires, sous `src/versions/{before,since}-<date>/`
- Modify: `ConfigCommand`, `WaystonesCommand`, `ModBlocks`, `ModItems`, `WaystoneBlock`, `WaystoneStyle`, `Buttons`, `PagedGui`, `Teleporter`,
  `WaystoneRecipeGenerator` ; tests qui utilisent les noms du tableau de la conception
- Move: `mixin/ServerGamePacketListenerImplMixin.java` vers les deux dossiers de 26.3 (même nom, `menhir.mixins.json` inchangé)
- Test: `src/gametest/.../MiningGameTest.java`

**Interfaces** (paquet `io.github.quentingimenez.menhir.version`) :

| Date | Classe | Signatures | `before` | `since` |
|---|---|---|---|---|
| 26.4 | `TextArguments` | `ArgumentType<String> word()`, `string()`, `greedyString()` ; `String getString(CommandContext<?>, String)` | `StringArgumentType` de Brigadier | `StringArgument` du jeu |
| 26.3 | `BlockTraits` | `PushReaction IMMOVEABLE` | `PushReaction.BLOCK` | `PushReaction.IMMOVEABLE` |
| 26.3 | `ItemTraits` | `Item.Properties withoutSwing(Item.Properties)` | `SWING_ANIMATION` | `INTERACT_ANIMATION` |
| 26.3 | `PlainEntityBlock` | `abstract class … extends BaseEntityBlock`, constructeur `(Properties)` | définit `codec()` avec `MapCodec.unit(this)` | rien de plus |
| 26.3 | `RecipeGeneratorBase` | `abstract class … extends FabricRecipeProvider` ; `record Target(…)` ; `abstract static class Recipes extends RecipeProvider`, constructeur `(Target)` ; `protected abstract RecipeProvider create(Target)` | `Target(HolderLookup.Provider, RecipeOutput)` | `Target(BootstrapContext<Recipe<?>>, BootstrapContext<Advancement>)` |
| 26.2 | `CopperBlocks` | `Block COPPER_BLOCK, CUT_COPPER_SLAB, CHISELED_COPPER` | constantes simples | `.weathering().unaffected()` |
| 26.2 | `ColoredItems` | `Item WHITE_BANNER, GRAY_STAINED_GLASS_PANE` | constantes simples | `BANNER.white()`, `STAINED_GLASS_PANE.gray()` |

Tests seulement, paquet `…menhir.gametest.version` :

| Date | Classe | Signatures |
|---|---|---|
| 26.4 | `StyledText` | `void read(Component, BiConsumer<Style, String>)` |
| 26.4 | `CommandContexts` | `CommandBuildContext of(ServerLevel)` |
| 26.3 | `ServerCalls` | `void punch(ServerPlayer)` ; `StructureTemplateManager structures(MinecraftServer)` |
| 26.2 | `Entities` | `EntityType<…> ZOMBIE, HORSE, SHEEP, ITEM, OAK_BOAT, MINECART`, chacun avec son type exact |
| 26.2 | `Screens` | `@Nullable Screen current(Minecraft)` ; `void showHud(Minecraft, boolean)` |

- [ ] **Step 1: 26.4.** Créer les deux côtés et brancher. Vérifier : `verify` vert en 26.4 **et** 26.3.
- [ ] **Step 2: 26.3.** Pareil ; dans `Teleporter`, `getSpawnAABB(x, y, z)`, qui existe partout, sans classe à part. Vérifier : 26.2 compile, tests compris.
- [ ] **Step 3: 26.2.** Pareil. Vérifier : 26.1 compile, tests compris.
- [ ] **Step 4: Écrire `rightClicksNeverMine`** dans `MiningGameTest` : un `survivor` vise la pierre et `ServerCalls.punch` est envoyé tous les 4 ticks
  pendant 200 ticks, comme un clic droit maintenu.

```java
helper.assertTrue(helper.getBlockState(UPPER).getBlock() instanceof WaystoneBlock, "Mined by right clicks");
```

- [ ] **Step 5: Vérifier le test** : PASS sur les quatre lignes ; sabotage : `HELD = 5` dans `ServerPlayerGameModeMixin`, il échoue.
- [ ] **Step 6: Relire** : aucun `import` d'une classe propre à une version hors de `src/versions`.

### Task 4: Données générées par version

**Files:**
- Modify: `build.gradle`, `.gitignore`, `PackFilesTest.java`, `ResultsLookTest.java`
- Create: `src/generated/26.1/`, `src/generated/26.2/` (par `runDatagen`, jamais à la main)
- Test: `src/gametest/.../SaveGameTest.java`

**Interfaces:**
- Consumes: `generated_data` et `menhir.generated` de la tâche 1.

- [ ] **Step 1: Voir l'échec** : `runGameTest -Pminecraft_line=26.2`. Attendu : 5 échecs, dont `breakingTheBottomDropsOne` (`expected 1: was 2`) et
  `anEnderEyeShowsEveryRecipe`.
- [ ] **Step 2: Brancher `generated_data`** dans `configureDataGeneration { outputDirectory }`, `generatedData()` de `checkGeneratedData` et les deux tests.
  `src/main/generated` ne doit pas entrer dans le jar des lignes 26.1 et 26.2.
- [ ] **Step 3: Supprimer `<generated_data>/.cache` au début de `runDatagen`** : sinon il croit à jour des fichiers remis à l'ancien contenu
  (vu pendant l'essai). Ajouter `src/generated/*/.cache/` à `.gitignore`.
- [ ] **Step 4: Générer 26.1 et 26.2** dans Coder et rapatrier les dossiers avec `scp`. En 26.4, `git status` ne montre aucun changement dans `src/main/generated`.
- [ ] **Step 5: Vérifier** : `verify` vert sur les quatre lignes. Contrôle : `Couldn't parse data file` est absent des quatre journaux.
- [ ] **Step 6: Sauvegarde d'une ligne à l'autre** : enregistrer avec le jar 26.1 un `waystones.dat` qui a une pierre nommée, une icône bannière, une privée et un
  favori, le garder dans `src/gametest/resources/compatibility/line-26.1.dat`, et écrire `aWorldOf261KeepsItsWaystones` dans `SaveGameTest`
  sur le modèle du test de `first-format.dat`. PASS sur les quatre lignes.

### Task 5: Vrais clients

**Files:**
- Modify: `gradle/clients.gradle`

- [ ] **Step 1: Arrêter `runHorizon` hors de la ligne 26.4** avec le message `Horizon only plays Minecraft 26.4` ; `clients` n'y joue que le jeu de Mojang.
- [ ] **Step 2: Jouer `look` et `mining`** avec le jeu de Mojang sur 26.1, 26.2 et 26.3, et avec les deux jeux sur 26.4, chacun dans sa copie (commandes du skill
  `waystones`).
- [ ] **Step 3: Regarder chaque image** à côté de celle de 26.4. Un écart de rendu du mod se corrige ; un écart du jeu lui-même est noté dans le rapport.

### Task 6: CI, release et veille

**Files:**
- Modify: `.github/workflows/ci.yml`, `clients.yml`, `release.yml`
- Create: `.github/workflows/newest.yml`, `gradle/newest.py`, `gradle/newest_test.py`

**Interfaces:**
- Produces: `python3 gradle/newest.py versions/26.4.properties` écrit les options `-P…` à essayer, ou rien s'il n'y a rien de nouveau ou si une
  bibliothèque manque encore (raison sur la sortie d'erreur).

- [ ] **Step 1: `ci.yml`** : matrice `line: ["26.1", "26.2", "26.3", "26.4"]`, `fail-fast: false`, job `line`, artefact `jar-<ligne>`. Job `verify` nommé exactement `Verify`
  (contrôle exigé par `main`), `needs: line`, `if: always()`, qui échoue si `needs.line.result` n'est pas `success`. Les
  fichiers `versions/*.properties` entrent dans `cache-dependency-path`.
- [ ] **Step 2: `clients.yml`** : `ClientGameTest` sur les quatre lignes, `Horizon` sur 26.4 ; `versions/**` et `src/versions/**` dans `paths` ; ligne dans le nom des artefacts.
- [ ] **Step 3: `release.yml`** : télécharger `jar-*` avec `merge-multiple: true`, refuser de publier s'il n'y a pas exactement quatre jars, et dire dans les notes quel jar va
  avec quelle version.
- [ ] **Step 4: Écrire `newest_test.py`** (réponses de Mojang et des dépôts Maven simulées) : même version → rien ; `26.5` avec toutes les bibliothèques → les cinq
  options ; `26.5` sans Polymer → rien et la raison ; `26.10` plus récent que `26.4.1` ; snapshot ignoré ; réponse illisible → erreur.
- [ ] **Step 5: Écrire `newest.py`** et ajouter ses tests à `verify`, à côté de `testHorizonScript`.
- [ ] **Step 6: `newest.yml`** : chaque nuit à 03:47 UTC et à la demande, `./gradlew --no-daemon build` avec ces options ; rien à faire → vert.

### Task 7: Textes, skill et vérification finale

**Files:**
- Modify: `README.md`, `README.fr.md`, `gradle.properties` (`mod_version = 1.2.0`), skill `waystones`

- [ ] **Step 1: Les deux README** : badge `26.1 – 26.4` ; dans la partie serveur, un tableau « version de Minecraft → jar » ; une phrase disant que Geyser choisit les
  versions ouvertes aux consoles ; `-Pminecraft_line` dans la partie développeur. Garder le titre `En fabriquer une`.
- [ ] **Step 2: Skill `waystones`** : lignes prises en charge, `src/versions`, ajout et retrait d'une ligne, piège du `.cache`, terrain de l'End.
- [ ] **Step 3: Vérifier** : `verify` sur les quatre lignes ; mutation des lignes changées selon le skill `verification-pipeline` ; les jobs de la tâche 5 rejoués si le code a
  changé depuis.
- [ ] **Step 4: Essayer chaque jar** sur un serveur Fabric vide de sa ligne : démarrage sans erreur, `/menhir` répond. Le jar 26.3 sur 26.4.1 : refus de Fabric.
- [ ] **Step 5: Rapport** : ce qui est vérifié, sur quel commit et avec quels clients ; Geyser et PS5 restent à essayer par l'utilisateur. Proposer commit et PR.
