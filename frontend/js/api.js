'use strict';
/* ==========================================================================
   COUCHE D'ACCES AU SERVEUR
   MOCK = true  : tout est simule dans le navigateur (mock-server.js), aucun backend requis.
   MOCK = false : appelle les routes REST du serveur Web Java (servlets), qui relaie vers RMI.
   Les pages n'appellent JAMAIS fetch directement : elles passent toutes par API.
   ========================================================================== */
const API = (() => {
  const MOCK = true;       // true = salles, roles, votes simules dans le navigateur (en attendant RMI)
  const MOCK_CHAT = false; // false = vrai chat : navigateur -> WebSocket -> serveur Web -> serveur TCP

  async function call(url, method = 'GET', body) {
    const res = await fetch(url, {
      method, headers: { 'Content-Type': 'application/json' }, body: body ? JSON.stringify(body) : undefined,
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.error || 'Erreur du serveur (' + res.status + ')');
    return data;
  }

  const real = {
    createRoom: (pseudo) => call('/api/rooms', 'POST', { pseudo }),                       // -> { playerId, room }
    joinRoom: (code, pseudo) => call(`/api/rooms/${code}/join`, 'POST', { pseudo }),      // -> { playerId, room }
    getRoom: (code) => call(`/api/rooms/${code}`),                                        // -> RoomDTO
    startGame: (code, playerId) => call(`/api/rooms/${code}/start`, 'POST', { playerId }),
    getState: (playerId) => call(`/api/game/state?playerId=${encodeURIComponent(playerId)}`), // -> GameStateDTO
    vote: (playerId, optionId) => call('/api/game/vote', 'POST', { playerId, optionId }),
    useCapacity: (playerId) => call('/api/game/capacity', 'POST', { playerId }),          // -> { message, resetVote }
    getResults: (playerId) => call(`/api/game/results?playerId=${encodeURIComponent(playerId)}`), // -> GameResultDTO
    leave: (code, playerId) => call(`/api/rooms/${code}/leave`, 'POST', { playerId }),
    reconnect: (playerId) => call('/api/reconnect', 'POST', { playerId }),
  };

  return { MOCK, MOCK_CHAT, ...(MOCK ? MockServer : real) };
})();
