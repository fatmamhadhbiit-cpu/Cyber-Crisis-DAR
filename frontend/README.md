# Cyber Crisis : interface Web (frontend)

HTML, CSS et JavaScript pur, sans bibliothèque. Polices : Orbitron + Exo 2 (Google Fonts).

## Lancer en mode démo (sans backend)

Ouvrir un terminal dans ce dossier :

    python -m http.server 8000

Puis ouvrir http://localhost:8000 . Ajouter `?fast` à l'URL pour accélérer les animations pendant les tests
(`http://localhost:8000/index.html?fast`).

En mode démo, un serveur simulé (`js/mock-server.js`) joue le rôle du serveur RMI, et deux joueurs simulés
(Fatma, Sarra) discutent et votent. Parcours : accueil, salle d'attente, 3 rounds avec votes, résultats.

## Pages

| Fichier | Écran | Script |
|---|---|---|
| `index.html` | Accueil (créer / rejoindre / aide) | `js/accueil.js` |
| `salle.html` | Salle d'attente | `js/salle.js` |
| `jeu.html` | Jeu : rounds, rôle, vote, chat | `js/jeu.js` |
| `resultats.html` | Résultats et bilan pédagogique | `js/resultats.js` |

Fichiers communs : `css/style.css` (design system et animations), `js/app.js` (utilitaires),
`js/api.js` (accès serveur), `js/chat.js` (chat), `js/mock-server.js` (démo uniquement).

## Passer au vrai serveur (Sprint 2)

1. Dans `js/api.js`, mettre `const MOCK = false;`
2. Retirer la balise `<script src="js/mock-server.js">` des 4 pages et supprimer le fichier.
3. Servir ce dossier depuis le serveur Web Java (Tomcat) pour éviter les problèmes CORS.
4. Faire répondre les servlets avec les formats JSON ci-dessous.

| Appel (api.js) | Route | Réponse attendue |
|---|---|---|
| `createRoom(pseudo)` | `POST /api/rooms` | `{ playerId, room }` |
| `joinRoom(code, pseudo)` | `POST /api/rooms/{code}/join` | `{ playerId, room }` |
| `getRoom(code)` | `GET /api/rooms/{code}` | `room` |
| `startGame(code, playerId)` | `POST /api/rooms/{code}/start` | `room` |
| `getState(playerId)` | `GET /api/game/state?playerId=` | état de la partie |
| `vote(playerId, optionId)` | `POST /api/game/vote` | `{ ok: true }` |
| `useCapacity(playerId)` | `POST /api/game/capacity` | `{ message, resetVote }` |
| `getResults(playerId)` | `GET /api/game/results?playerId=` | résultats |
| `leave(code, playerId)` | `POST /api/rooms/{code}/leave` | `{ ok: true }` |

Erreurs : code HTTP 4xx et corps `{ "error": "message en français" }` (affiché tel quel à l'utilisateur).

Formats :

    room  = { code, hostId, started, maxPlayers: 4, players: [{ id, pseudo, connected }] }
    état  = { code, status: "WAITING|RUNNING|FINISHED", round: 1..3, roundName,
              scenario: { title, text }, options: [{ id, label, desc }], allowed: null | ["A","B"],
              myRole, privateInfo, capacity: { name, used },
              indicators: { security, availability, trust },
              myVote, outcomeSeq, tieSeq,
              lastOutcome: { round, optionId, label, delta: { security, availability, trust }, tieBreak },
              players: [{ pseudo, voted, connected, me }] }
    résultats = { win, collective, indicators, ranking: [{ pseudo, score }], best,
                  debrief: { good, bad, remember } }

`allowed` n'est rempli que lors d'un second vote après égalité. `outcomeSeq` augmente à chaque round résolu
et `tieSeq` à chaque égalité : le navigateur s'en sert pour déclencher les animations.

## Chat (TCP)

`js/chat.js` ouvre un WebSocket vers `/ws/chat`. Le serveur Web relaie vers le serveur TCP. Messages JSON :
`JOIN_CHAT`, `CHAT_MESSAGE`, `LEAVE_CHAT` (envoyés) et `USER_JOINED`, `USER_LEFT`, `CHAT_ERROR` (reçus).
Les messages sont affichés avec `textContent` : aucun HTML reçu n'est interprété.

## Règle d'or

Les règles du jeu (votes, scores, départage) vivent uniquement dans le serveur RMI. Le navigateur affiche
l'état reçu et envoie les actions de l'utilisateur.

## Accessibilité

Navigation au clavier, focus visible, `aria-live` pour le chat et les statuts, animations réduites si le
système le demande (`prefers-reduced-motion`), mise en page adaptée mobile et tablette.
