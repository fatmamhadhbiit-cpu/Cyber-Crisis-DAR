# Cyber Crisis : serious game multijoueur (DAR)

Application Web distribuée Java : une équipe de 2 à 4 joueurs gère une crise informatique en 3 rounds
(Identification, Intervention, Récupération). Rôles secrets, informations privées, chat, vote collectif.

## Architecture

    Navigateur (HTML/CSS/JS)
          |  HTTP/REST + WebSocket
          v
    Serveur Web Java (8080)  -- ne contient aucune règle de jeu : il traduit
          |  Java RMI (1099)                |  Socket TCP (5000)
          v                                 v
    Serveur RMI : logique du jeu       Serveur TCP : chat par salle
    (salles, rôles, votes, scores,     (1 thread par client)
     reconnexion, transfert d'hôte)

| Module | Rôle |
|---|---|
| `shared` | DTO, énumérations, scénarios et interface RMI `GameServiceRemote` |
| `rmi-server` | Serveur RMI (`RmiServer`, `GameServiceImpl`) : toutes les règles du jeu |
| `tcp-server` | Serveur TCP du chat (`TCPServer`, `ClientHandler`) |
| `web-server` | Serveur Web : fichiers du `frontend`, API REST vers RMI, WebSocket vers TCP |
| `frontend` | Interface Web en français |
| `web-gateway` | Ancien prototype, **ne pas lancer** (même port 8080 que `web-server`) |

## Lancer (dans cet ordre, depuis la racine du projet)

1. `fr.cybercrisis.rmi.server.RmiServer` (port 1099)
2. `fr.cybercrisis.tcp.server.TCPServer` (port 5000)
3. `fr.cybercrisis.web.WebServer` (port 8080)
4. Ouvrir http://localhost:8080 (pas `index.html` en double-clic)

Pour tester à deux : un navigateur normal + une fenêtre privée (ou deux onglets), même adresse.
Options : `-Dweb.port=`, `-Drmi.host=`, `-Dtcp.host=`, `-Dfrontend.dir=CHEMIN/frontend`.

## Règles du jeu (côté serveur RMI uniquement)

- Indicateurs Sécurité / Disponibilité / Confiance : départ 50, bornés entre 0 et 100.
- Victoire : score collectif (moyenne) >= 60 et aucun indicateur sous 30.
- Vote : un vote par joueur et par round ; en cas d'égalité, nouveau vote entre les options à égalité ;
  si l'égalité persiste, la voix du Coordinateur tranche, sinon celle de l'hôte.
- Score individuel par round : +10 voté, +10 capacité utilisée, +5 message dans le chat, +5 vote adopté.
- Rôles : 4 joueurs = un rôle chacun, 3 joueurs = trois rôles, 2 joueurs = deux rôles chacun.
- Déconnexion : sans signe de vie pendant 20 s, un joueur est déconnecté (il garde rôle et score, il peut
  revenir) ; en salle d'attente il est retiré. Si l'hôte part, un nouvel hôte est désigné automatiquement.

## Protocoles

- API REST : voir `frontend/README.md` (routes et formats JSON).
- Chat TCP : lignes `JOIN|CODE|pseudo` puis `MSG|texte` ; le serveur Web le traduit en JSON pour le navigateur
  (`JOIN_CHAT`, `CHAT_MESSAGE`, `LEAVE_CHAT`, `USER_JOINED`, `USER_LEFT`, `CHAT_ERROR`).
  ##  Vidéo de démonstration

La vidéo de démonstration de notre application Cyber Crisis est disponible ici :

[▶ Voir la démonstration de Cyber Crisis](https://github.com/fatmamhadhbiit-cpu/Cyber-Crisis-DAR/releases/tag/v1.0-demo)
## 🎥 Démonstration vidéo

Une démonstration de notre application **Cyber Crisis** est disponible ici :

[▶ Voir la vidéo de démonstration](https://github.com/fatmamhadhbiit-cpu/Cyber-Crisis-DAR/releases/tag/v1.0-demo-video)
