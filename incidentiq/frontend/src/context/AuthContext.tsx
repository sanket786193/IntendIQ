import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { setOnUnauthorizedHandler, tokenStore } from '@/lib/apiClient';
import { authApi } from '@/lib/endpoints';
import { appQueryClient } from '@/lib/queryClient';
import type { UserProfile } from '@/types/api';

interface AuthContextValue {
  user: UserProfile | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  login: (email: string, password: string) => Promise<void>;
  register: (payload: {
    firstName: string;
    lastName: string;
    email: string;
    password: string;
  }) => Promise<void>;
  logout: () => Promise<void>;
  refreshUser: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);

  const loadUser = useCallback(async () => {
    const tokens = tokenStore.get();
    if (!tokens?.refreshToken) {
      setUser(null);
      setIsLoading(false);
      return;
    }
    try {
      const profile = await authApi.me();
      setUser(profile);
    } catch {
      tokenStore.set(null);
      setUser(null);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    setOnUnauthorizedHandler(() => {
      appQueryClient.clear();
      setUser(null);
    });
    void loadUser();
    return () => setOnUnauthorizedHandler(null);
  }, [loadUser]);

  const login = async (email: string, password: string) => {
    const tokens = await authApi.login({ email, password });
    appQueryClient.clear();
    tokenStore.set(tokens);
    const profile = await authApi.me();
    setUser(profile);
  };

  const register = async (payload: {
    firstName: string;
    lastName: string;
    email: string;
    password: string;
  }) => {
    await authApi.register(payload);
    await login(payload.email, payload.password);
  };

  const logout = async () => {
    const tokens = tokenStore.get();
    try {
      if (tokens?.refreshToken) {
        await authApi.logout(tokens.refreshToken);
      }
    } catch {
      // Clear local session regardless
    } finally {
      tokenStore.set(null);
      try {
        localStorage.removeItem('iiq_active_project');
        if (user?.id) {
          sessionStorage.removeItem(`setup-${user.id}`);
        }
      } catch {
        // Ignore storage restricted frames
      }
      appQueryClient.clear();
      setUser(null);
    }
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        isLoading,
        isAuthenticated: Boolean(user),
        login,
        register,
        logout,
        refreshUser: loadUser,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
