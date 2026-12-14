/**
 * Keeps short-lived access tokens in memory and the rotating refresh token in
 * sessionStorage so a page reload in the same tab can restore the session.
 */
const REFRESH_TOKEN_KEY = 'mealrelay.refreshToken';

function readStoredRefreshToken() {
  try {
    return typeof window !== 'undefined' ? window.sessionStorage.getItem(REFRESH_TOKEN_KEY) : null;
  } catch {
    return null;
  }
}

let accessToken = null;
let refreshToken = readStoredRefreshToken();

function persistRefreshToken(token) {
  try {
    if (typeof window === 'undefined') return;
    if (token) {
      window.sessionStorage.setItem(REFRESH_TOKEN_KEY, token);
    } else {
      window.sessionStorage.removeItem(REFRESH_TOKEN_KEY);
    }
  } catch {
    // Keep the in-memory session working when browser storage is unavailable.
  }
}

export const tokenStore = {
  getAccessToken: () => accessToken,
  getRefreshToken: () => refreshToken || readStoredRefreshToken(),
  setTokens: (nextAccessToken, nextRefreshToken) => {
    accessToken = nextAccessToken || null;
    if (nextRefreshToken !== undefined) {
      refreshToken = nextRefreshToken || null;
      persistRefreshToken(refreshToken);
    }
  },
  clear: () => {
    accessToken = null;
    refreshToken = null;
    persistRefreshToken(null);
  },
};
