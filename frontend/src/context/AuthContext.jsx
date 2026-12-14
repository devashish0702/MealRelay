import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { authApi } from '../api/authApi';
import { subscribeUnauthorized } from '../api/client';
import { tokenStore } from '../api/tokenStore';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  const clearSession = useCallback(() => {
    tokenStore.clear();
    setUser(null);
  }, []);

  useEffect(() => subscribeUnauthorized(clearSession), [clearSession]);

  useEffect(() => {
    let active = true;

    const restoreSession = async () => {
      try {
        if (!tokenStore.getAccessToken()) {
          const refreshToken = tokenStore.getRefreshToken();
          if (!refreshToken) return;

          const tokenPayload = await authApi.refresh(refreshToken);
          tokenStore.setTokens(tokenPayload.accessToken, tokenPayload.refreshToken);
        }

        const profile = await authApi.me();
        if (active) setUser(profile);
      } catch {
        if (active) clearSession();
      } finally {
        if (active) setLoading(false);
      }
    };

    restoreSession();
    return () => {
      active = false;
    };
  }, [clearSession]);

  const refreshCurrentUser = useCallback(async () => {
    if (!tokenStore.getAccessToken()) {
      setUser(null);
      return null;
    }
    const profile = await authApi.me();
    setUser(profile);
    return profile;
  }, []);

  const login = useCallback(async (credentials) => {
    setLoading(true);
    try {
      const tokenPayload = await authApi.login(credentials);
      tokenStore.setTokens(tokenPayload.accessToken, tokenPayload.refreshToken);
      const profile = await authApi.me();
      setUser(profile);
      return profile;
    } finally {
      setLoading(false);
    }
  }, []);

  const register = useCallback(async (registrationPayload) => {
    setLoading(true);
    try {
      const tokenPayload = await authApi.register(registrationPayload);
      tokenStore.setTokens(tokenPayload.accessToken, tokenPayload.refreshToken);
      const profile = await authApi.me();
      setUser(profile);
      return profile;
    } finally {
      setLoading(false);
    }
  }, []);

  const logout = useCallback(async () => {
    const refreshToken = tokenStore.getRefreshToken();
    try {
      if (tokenStore.getAccessToken()) {
        await authApi.logout(refreshToken);
      }
    } catch {
      // Clear client session even if server token was already invalidated
    } finally {
      clearSession();
    }
  }, [clearSession]);

  const value = {
    user,
    loading,
    isAuthenticated: Boolean(user && tokenStore.getAccessToken()),
    login,
    register,
    logout,
    refreshCurrentUser,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}
