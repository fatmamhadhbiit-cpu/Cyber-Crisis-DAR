# Cyber Crisis
réalisé par: Eya Makni et Fatma Mhadhbi

## 1. Présentation du projet

**Cyber Crisis** est un jeu sérieux coopératif qui permet à une équipe
de joueurs de gérer des situations de crise informatique. Les joueurs
analysent des incidents, choisissent collectivement des actions et
observent les conséquences de leurs décisions sur trois indicateurs :

-   **Sécurité**
-   **Disponibilité**
-   **Confiance**

Le projet est réalisé dans le cadre du module **DAR (Développement
d'Applications Réparties)**. Il met en pratique plusieurs mécanismes de
communication répartie : Java RMI, TCP, HTTP et WebSocket.

## 2. Architecture générale

Le projet est organisé en plusieurs modules Maven :

  `shared`                            Classes partagées : DTO,
                                      énumérations, scénarios et
                                      interface RMI

  `rmi-server`                        Serveur RMI et logique principale
                                      du jeu : salles, joueurs, votes,
                                      scénarios et scores

  `tcp-server`                        Serveur TCP utilisé pour la
                                      communication entre les joueurs

  `web-server`                        Serveur web qui fournit l'interface
                                      frontend et assure le relais du
                                      chat WebSocket vers TCP

  `web-gateway`                       Passerelle HTTP entre le frontend
                                      et les services Java, avec un
                                      client RMI
  -----------------------------------------------------------------------

### Technologies utilisées

-   Java 21
-   Maven
-   Java RMI
-   TCP / Sockets
-   HTTP
-   WebSocket
-   HTML, CSS et JavaScript

## 3. Structure du projet

``` text
Cyber-Crisis/
├── pom.xml
├── shared/
│   └── src/main/java/
├── rmi-server/
│   └── src/main/java/
├── tcp-server/
│   └── src/main/java/
├── web-server/
│   └── src/main/java/
├── web-gateway/
│   └── src/main/java/
├── frontend/
│   ├── index.html
│   ├── jeu.html
│   ├── salle.html
│   ├── resultats.html
│   ├── css/
│   └── js/
└── docs/
```

## 4. Règles principales du jeu

-   Une partie se déroule avec une équipe coopérative de **2 à 4
    joueurs**.
-   La partie comporte trois rounds :
    1.  **Identification**
    2.  **Intervention**
    3.  **Récupération**
-   Les trois indicateurs commencent à **50 points**.
-   Les indicateurs évoluent selon les effets des décisions et restent
    compris entre **0 et 100**.
-   Les joueurs votent pour choisir une solution.

### Gestion des égalités

1.  Chaque joueur vote une première fois.
2.  En cas d'égalité, un deuxième vote est organisé.
3.  Si l'égalité persiste, le ou les joueurs ayant le score individuel
    le plus élevé choisissent la solution.
4.  Si plusieurs joueurs possèdent le score individuel le plus élevé,
    ils doivent se concerter et se mettre d'accord sur une même
    solution.

Tous les joueurs continuent la partie dans la même équipe.

### Condition de réussite

Le score collectif correspond à la moyenne des trois indicateurs. La
partie est réussie si :

-   le score collectif est supérieur ou égal à **60** ;
-   chaque indicateur est supérieur ou égal à **30**.

## 5. Pré-requis

Avant de lancer le projet, installer :

-   **JDK 21**
-   **Apache Maven**
-   Un environnement de développement Java **IntelliJ IDEA**

Vérifier les installations dans un terminal :

``` bash
java -version
mvn -version
```

## 6. Compilation du projet

Depuis le répertoire racine du projet, exécuter :

``` bash
mvn clean install
```

<img width="679" height="262" alt="image" src="https://github.com/user-attachments/assets/c693f90b-b14b-4713-9d54-711847b26d06" />



Cette commande compile les modules Maven et installe les dépendances
entre les modules.

## 7. Lancement des serveurs

Les serveurs doivent être lancés dans des terminaux ou des
configurations d'exécution séparés.

### 7.1 Serveur RMI

Lancer la classe principale :

``` text
fr.cybercrisis.rmi.server.RmiServer
```

Le serveur RMI utilise le port **1099** et publie le service
`CyberCrisisService`.

### 7.2 Serveur TCP

Lancer la classe principale du serveur TCP dans le module `tcp-server`.

Le serveur TCP écoute sur le port **5000** et attend les connexions des
joueurs pour le chat.

### 7.3 Serveur Web

Lancer la classe principale :

``` text
fr.cybercrisis.web.WebServer
```

Le serveur Web utilise le port **8081**. L'interface est accessible à
l'adresse :

http://localhost:8081

Le point d'accès WebSocket du chat est :

``` text
ws://localhost:8081/ws/chat
```

Le serveur Web relaie les messages du chat vers le serveur TCP sur le
port **5000**.

### 7.4 Web Gateway

Lancer la classe principale du Gateway dans le module `web-gateway`.

Le Gateway utilise le port **8080**. Ses points de contrôle sont :

-   http://localhost:8080/api/health
-   http://localhost:8080/api/rooms

Le point `/api/health` permet de vérifier que le Gateway est démarré.


## 8. Test du service RMI

Le module `rmi-server` contient une classe de test :

``` text
fr.cybercrisis.rmi.RmiClientTest
```

Elle permet notamment de vérifier :

-   la connexion au registre RMI ;
-   la création et la jonction à une salle ;
-   le démarrage d'une partie ;
-   la récupération du scénario et des indicateurs ;
-   le vote, le deuxième vote en cas d'égalité et la consultation en cas
    d'égalité persistante ;
-   le passage au round suivant.

Le serveur RMI doit être démarré avant l'exécution du client de test.

## 9. Accès à l'application

Une fois le serveur Web démarré, ouvrir :

http://localhost:8081

Pour vérifier le Gateway, ouvrir :

http://localhost:8080/api/health

## 10. Ports utilisés

  Service           Port
  ------------- --------
  Serveur RMI     `1099`
  Serveur TCP     `5000`
  Serveur Web     `8081`
  Web Gateway     `8080`

## 11. Équipe et répartition du travail

Le projet est développé en équipe. Les principales responsabilités sont
réparties entre :

-   **Partie RMI et logique du jeu :** gestion des salles et des
    joueurs, scénarios, votes, indicateurs, scores et communication RMI.
-   **Partie TCP et interface :** serveur de chat TCP, relais WebSocket,
    interface frontend et intégration de l'affichage.



