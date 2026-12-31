# SMARS Control

Application Android (Java) qui pilote en Wi-Fi un robot SMARS à chenilles équipé d'une ESP32-CAM.
Un seul contrôle : un petit robot que l'on pousse avec le pouce.

![Accueil : le robot est trouvé](docs/accueil.png)
![Simulation : le robot suit une balle rouge](docs/simulation.png)

**[Télécharger l'application (APK)](https://github.com/benabboufatimazohra/smars-control/raw/main/apk/SMARS-Control.apk)** : Android 8 ou plus récent.

## Fonctions

- Recherche automatique du robot sur le Wi-Fi
- Vidéo de la caméra en direct
- Conduite : haut = avancer, bas = reculer, côtés = pivoter, lâcher = arrêt
- Suivi automatique d'un objet rouge
- Bouton STOP
- Simulation, pour essayer sans robot
- Français et anglais

Installation, connexion à l'ESP32, vérification et dépannage : [guide illustré (PDF)](docs/guide.pdf).

## Lancer le projet

Android Studio > File > Open > ce dossier, puis Run. Android 8 ou plus récent.
Tests : `./gradlew test`

## Dialogue avec l'ESP32

| Requête HTTP | Rôle |
|---|---|
| `GET /status` | Trouver le robot, vérifier la liaison |
| `GET /drive?cmd=..&left=..&right=..` | Moteurs, de -255 à 255 |
| `GET /stop` | Arrêt |
| `GET :81/stream` | Images de la caméra (MJPEG) |

Les ordres sont répétés pendant la conduite, car l'ESP32 coupe les moteurs après 600 ms de silence.
Ils passent tous par une seule connexion : la carte n'en accepte que 7.

Le code Arduino de la carte n'est pas dans ce dépôt.

## Organisation du code

| Fichier | Rôle |
|---|---|
| `MainActivity`, `DriveActivity` | Les deux écrans |
| `ui/PadView` | Le robot que l'on pousse |
| `ui/RobotArt`, `ui/BuddyView`, `ui/CameraView` | Dessins et image de la caméra |
| `robot/DriveMath` | Position du pouce convertie en vitesses des moteurs |
| `robot/HttpRobot`, `robot/RobotApi` | Liaison avec l'ESP32 |
| `robot/SimRobot` | Robot simulé |
| `robot/RedTracker`, `robot/ChaseController` | Détection du rouge et pilote automatique |
| `robot/RobotScanner`, `WifiNetworks` | Recherche du robot sur le Wi-Fi |
