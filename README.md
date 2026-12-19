# Réservation de matériel · Code 212

Service Java 17 pour un catalogue de matériel et la réservation de créneaux. Le domaine gère les réservations, les conflits horaires et les annulations en mémoire. Le serveur HTTP de démonstration expose trois routes GET et écoute uniquement sur la machine locale. Les opérations métier de création et d’annulation sont couvertes par les tests et restent dans le service Java.

## Démarrage local

Avec un JDK 17+, Maven 3.9+ et accès à Maven Central ou au miroir de l’établissement pour le premier build :

```sh
mvn -B clean verify
java -jar target/reservations-1.0.0.jar 8080
```

Depuis un second terminal :

```sh
curl -fsS http://127.0.0.1:8080/health
curl -fsS http://127.0.0.1:8080/materiels
curl -fsS http://127.0.0.1:8080/reservations
```

La première commande renvoie `ok`. Le catalogue contient trois matériels et une réservation de démonstration apparaît dans la liste. Arrêtez le serveur avec Ctrl+C.

## Jenkins

Versionnez le contenu de cette archive à la racine d’un dépôt Git. Utilisez un agent Linux disposant de Git, du JDK 17+ et de Maven dans le PATH. Si plusieurs agents ont des configurations différentes, remplacez `agent any` par un bloc `agent { label 'LABEL_DU_LABO' }`. Créez un job Pipeline avec **Pipeline script from SCM**, sélectionnez Git et indiquez `Jenkinsfile` comme chemin du script. Le pipeline initial récupère les sources et lance Maven. Les TP indiquent les étapes à ajouter au fil des séances.
