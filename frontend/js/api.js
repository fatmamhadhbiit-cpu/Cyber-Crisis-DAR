'use strict';
/* ==========================================================================
   COUCHE D'ACCES AU SERVEUR
   Toutes les pages passent par API : elles n'appellent jamais fetch directement.
   Le serveur Web Java (port 8080) relaie les actions vers le serveur RMI
   et le chat vers le serveur TCP.
   ========================================================================== */
const API = (() => {
  const MOCK = false;       // plus de simulation : tout vient du vrai serveur
  const MOCK_CHAT = false;  // chat reel : navigateur -> WebSocket -> serveur Web -> serveur TCP

  async function call(url, method = 'GET', body) {
    let res;
    try {
      res = await fetch(url, {
        method, headers: { 'Content-Type': 'application/json' }, body: body ? JSON.stringify(body) : undefined,
      });
    } catch (e) {
      throw new Error('Serveur injoignable : vérifiez que le serveur Web est démarré.');
    }
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.error || 'Erreur du serveur (' + res.status + ')');
    return data;
  }

  const me = () => encodeURIComponent(CC.store.get('playerId') || '');

  return {
    MOCK, MOCK_CHAT,
    createRoom: (pseudo) => call('/api/rooms', 'POST', { pseudo }),                       // -> { playerId, room }
    joinRoom: (code, pseudo) => call(`/api/rooms/${encodeURIComponent(code)}/join`, 'POST', { pseudo }), // -> { playerId, room }
    getRoom: (code) => call(`/api/rooms/${encodeURIComponent(code)}?playerId=${me()}`),   // -> room (le playerId sert de signe de vie)
    startGame: (code, playerId) => call(`/api/rooms/${encodeURIComponent(code)}/start`, 'POST', { playerId }),
    getState: (playerId) => call(`/api/game/state?playerId=${encodeURIComponent(playerId)}`),
    vote: (playerId, optionId) => call('/api/game/vote', 'POST', { playerId, optionId }),
    useCapacity: (playerId) => call('/api/game/capacity', 'POST', { playerId }),          // -> { message, resetVote }
    getResults: (playerId) => call(`/api/game/results?playerId=${encodeURIComponent(playerId)}`),
    leave: (code, playerId) => call(`/api/rooms/${encodeURIComponent(code)}/leave`, 'POST', { playerId }),
    reconnect: (playerId) => call('/api/reconnect', 'POST', { playerId }),
  };
})();
