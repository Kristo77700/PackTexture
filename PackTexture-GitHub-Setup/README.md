# PackTexture 1.0.0 — Paper 26.3

Plugin indépendant destiné à afficher des modèles 3D d'objets (`ItemDisplay`) à la place du corps vanilla des mobs Aventhyr.

## Contenu
- Détection du PDC `aventhyr:mob_id` (et recherche de toute clé PDC nommée `mob_id` en secours).
- Association par identifiant dans `config.yml`.
- Affichage du modèle via `minecraft:item_model` (Paper 26.3).
- Suppression du visuel à la mort et reconstruction au chargement du chunk.
- Commandes `/packtexture list`, `/packtexture reload`, `/packtexture test <id>`.

## Compilation
Prérequis : JDK 25 et Gradle 9.x.
Dans ce dossier, exécuter `gradle build`.
Le JAR sera créé dans `build/libs/PackTexture-1.0.0.jar`.

## Installation
1. Compiler le plugin.
2. Copier `PackTexture-1.0.0.jar` dans `plugins/`.
3. Installer/faire télécharger le resource pack `PackTexture-ResourcePack-26.3.zip` à tous les joueurs.
4. Redémarrer Paper.
5. Vérifier avec `/packtexture list`, puis tester avec `/packtexture test slime_roi`.

## Important
Le plugin et le resource pack doivent être installés ensemble. Le resource pack seul ne change pas les entités vanilla. Le système utilise un ItemDisplay passager et masque le corps vanilla sans changer les statistiques/IA du mob.
Le code cible Paper 26.3 et Java 25. Vérifier sur une copie de sauvegarde avant mise en production.
