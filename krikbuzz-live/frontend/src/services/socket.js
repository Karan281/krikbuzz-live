/**
 * Resilient WebSocket client for Krikbuzz Live.
 * Connects to /ws?matchId={matchId}&since={lastSeq}, automatically reconnects with
 * exponential backoff, and tracks lastSeq so every missed delivery is replayed in order.
 */
export function createMatchSocket({ matchId, initialSince = 0, onEvent, onStatusChange }) {
  let ws = null;
  let closedByUser = false;
  let lastSeq = initialSince;
  let retryDelay = 1000;
  let retryTimer = null;
  let pingTimer = null;

  const buildUrl = () => {
    const configured = import.meta.env.VITE_WS_BASE_URL;
    if (configured) {
      return `${configured.replace(/\/$/, '')}/ws?matchId=${encodeURIComponent(matchId)}&since=${lastSeq}`;
    }
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    return `${protocol}//${window.location.host}/ws?matchId=${encodeURIComponent(matchId)}&since=${lastSeq}`;
  };

  const connect = () => {
    if (closedByUser) return;
    onStatusChange?.('connecting');
    try {
      ws = new WebSocket(buildUrl());
    } catch {
      scheduleReconnect();
      return;
    }

    ws.onopen = () => {
      retryDelay = 1000;
      onStatusChange?.('live');
      pingTimer = window.setInterval(() => {
        if (ws && ws.readyState === WebSocket.OPEN) {
          ws.send('ping');
        }
      }, 25000);
    };

    ws.onmessage = (event) => {
      try {
        const data = JSON.parse(event.data);
        if (data.type === 'ball' && typeof data.seq === 'number') {
          if (data.seq <= lastSeq) return; // Deduplicate strictly
          lastSeq = data.seq;
        } else if (data.type === 'connected' && typeof data.lastSeq === 'number') {
          lastSeq = Math.max(lastSeq, data.lastSeq);
        }
        onEvent?.(data);
      } catch {
        // Ignore malformed non-JSON frame
      }
    };

    ws.onerror = () => {
      onStatusChange?.('reconnecting');
    };

    ws.onclose = () => {
      if (pingTimer) {
        window.clearInterval(pingTimer);
        pingTimer = null;
      }
      if (!closedByUser) {
        onStatusChange?.('reconnecting');
        scheduleReconnect();
      } else {
        onStatusChange?.('offline');
      }
    };
  };

  const scheduleReconnect = () => {
    if (closedByUser) return;
    if (retryTimer) window.clearTimeout(retryTimer);
    retryTimer = window.setTimeout(() => {
      retryDelay = Math.min(retryDelay * 1.6, 8000);
      connect();
    }, retryDelay);
  };

  connect();

  return {
    setSince(seq) {
      if (typeof seq === 'number' && seq > lastSeq) {
        lastSeq = seq;
      }
    },
    close() {
      closedByUser = true;
      if (retryTimer) window.clearTimeout(retryTimer);
      if (pingTimer) window.clearInterval(pingTimer);
      if (ws) ws.close();
    },
  };
}
