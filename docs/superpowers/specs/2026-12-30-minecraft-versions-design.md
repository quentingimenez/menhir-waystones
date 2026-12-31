# Prendre en charge Minecraft 26.1, 26.2, 26.3 et 26.4

## Pourquoi

Le mod ne marche que sur la dernière version de Minecraft. Un serveur resté en 26.1, 26.2 ou 26.3 ne peut pas l'installer.
À l'inverse, le jar actuel accepte « 26.4 ou plus » : il s'installerait sur une 26.5 sans jamais y avoir été testé.

« Compatibilité » veut dire ici la version du **serveur**. Un joueur qui se connecte avec une autre version que lui est un
autre sujet.

## Ce qui est mesuré (commit 81c5f73, dans Coder, copies jetables)

| Minecraft | Code actuel | Après adaptation jetable |
|---|---|---|
| 26.4 et 26.4.1 | 206 tests en jeu sur 206 | |
| 26.3 | 9 erreurs de compilation | 206 sur 206 |
| 26.2 | 20 erreurs | 206 sur 206 |
| 26.1.2 | 26 erreurs | 206 sur 206 |

Pas mesuré : les vrais clients (menus, minage à la souris), Geyser, et un vrai serveur, sur 26.1, 26.2 et 26.3.

Les écarts ont chacun une date précise :

| Depuis | Dans le mod | Dans les tests seulement |
|---|---|---|
| 26.2 | blocs de cuivre, bannière et vitre colorées | types d'entités, écran et interface du client |
| 26.3 | minage (`Punch` au lieu de `Swing`), piston, animation, `codec()`, recettes | nom du gestionnaire de structures |
| 26.4 | arguments texte des commandes | lecture d'un texte stylé, contexte des commandes |

Les **données générées** changent aussi de format avant 26.3 (progrès des recettes, butin) et encore avant 26.2 (recettes).
Avec les fichiers de 26.4, un serveur 26.2 démarre, mais il rejette les progrès des recettes et une pierre cassée tombe en
double. C'est le piège le plus grave : rien ne l'annonce au joueur.

## Buts

- Un jar par ligne de Minecraft : 26.1, 26.2, 26.3, 26.4, tous dans la même release et avec la même version du mod.
- Les mêmes fonctions et les mêmes tests partout.
- Un jar refuse de démarrer sur une ligne pour laquelle il n'est pas fait.
- Savoir en une nuit qu'une nouvelle version de Minecraft est sortie et si le mod y marche.

## Hors du sujet

- 1.21.x et avant : autre Java, jeu obfusqué, autres menus. Ce serait un portage à part.
- 26.1, 26.1.1 et 26.4 tout court : chaque jar vise le dernier correctif de sa ligne.
- Snapshots, NeoForge, Modrinth, ViaVersion.

## Ce qui serait un échec

- Une sauvegarde, un identifiant ou une commande qui change (`contracts.md` reste entier).
- Une correction à recopier à la main d'une version à l'autre.
- Un test retiré ou sauté sur une ancienne version pour la faire passer.

## Approches

1. **Un jar par version, depuis la même branche : retenue.** Le code reste commun, les écarts vont dans de petits dossiers.
   Coût : quatre fois plus de CI.
2. Un seul jar : 26.4 refuse l'ancienne classe des commandes, 26.3 n'a pas la nouvelle, et Polymer, inclus dans le jar, est
   publié séparément pour chaque version.
3. Une branche par version : chaque correction serait à recopier trois fois.

## Conception

**Choisir la version.** `versions/<ligne>.properties` contient la version du jeu, celles des bibliothèques, la plage acceptée et
le dossier des données générées. `gradle.properties` garde `minecraft_line=26.4`, la ligne par défaut ; `-Pminecraft_line=26.2` en
choisit une autre. Une valeur donnée avec `-P` passe avant le fichier.

**Séparer le code.** Un écart est rangé par sa date, pas par version, donc rien n'est écrit deux fois :

```
src/versions/before-26.2   src/versions/since-26.2
src/versions/before-26.3   src/versions/since-26.3
src/versions/before-26.4   src/versions/since-26.4
```

Chaque dossier a `main/java` et `gametest/java`. Une ligne prend, pour chaque date, soit `before`, soit `since`. Les deux côtés
ont les mêmes classes et les mêmes signatures, dans le paquet `io.github.quentingimenez.menhir.version`. Abandonner 26.1 un jour :
supprimer `before-26.2` et ramener `since-26.2` dans le code commun.

**Données générées.** `src/main/generated` reste pour 26.3 et 26.4, qui sont identiques ; `src/generated/26.2` et
`src/generated/26.1` s'ajoutent. `verify` contrôle celui de la ligne testée.

**Plages acceptées.** 26.1 : `>=26.1.2 <26.2-` ; 26.2 : `>=26.2 <26.3-` ; 26.3 : `>=26.3 <26.4-` ; 26.4 : `>=26.4.1 <26.5-`. Le tiret
final exclut aussi les préversions de la ligne suivante.

**CI.** `verify` sur les quatre lignes. `main` exige un contrôle nommé exactement `Verify` : un dernier job garde ce nom et
n'est vert que si les quatre le sont. Le jeu de Mojang est joué sur les quatre lignes ; Horizon sur 26.4 seulement, car il ne
connaît que la dernière version. Une release publie les quatre jars, ou aucun.

**Veille.** Chaque nuit, un script demande à Mojang la dernière version sortie. Si elle est plus récente que celle du fichier
26.4 et que Fabric API, Polymer et sgui existent pour elle, les tests tournent dessus ; rouge s'ils échouent.

**README.** Les deux disent quel jar prendre, et que les consoles dépendent des versions que Geyser prend en charge.

## Choix à valider

- 26.4 devient « 26.4.1 ou plus », la règle « dernier correctif » étant la même partout.
- Le mod passe en 1.2.0.
- Avant 26.3, le paquet du coup de poing part aussi pour un clic droit : un test vérifie qu'il ne lance jamais le minage.
- Avant 26.3, l'animation supprimée sur la pierre portable l'est aussi pour l'attaque : le jeu n'avait qu'un réglage.
