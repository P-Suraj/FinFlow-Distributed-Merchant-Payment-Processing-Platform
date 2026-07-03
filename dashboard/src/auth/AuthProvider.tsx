import React, { createContext, useState, useEffect, ReactNode } from 'react';
import { authStorage } from './authStorage';
import { queryClient } from '../lib/queryClient';
import apiClient from '../lib/axios';

interface AuthContextType {
  apiKey: string | null;
  isAuthenticated: boolean;
  merchantName: string | null;
  merchantEmail: string | null;
  isLoading: boolean;
  login: (key: string) => Promise<void>;
  logout: () => void;
}

export const AuthContext = createContext<AuthContextType | undefined>(undefined);

export const AuthProvider: React.FC<{ children: ReactNode }> = ({ children }) => {
  const [apiKey, setApiKey] = useState<string | null>(authStorage.getApiKey());
  const [merchantName, setMerchantName] = useState<string | null>(null);
  const [merchantEmail, setMerchantEmail] = useState<string | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);

  const fetchProfile = async (key: string) => {
    try {
      // Temporarily store it so the Axios interceptor picks it up
      authStorage.setApiKey(key);
      const response = await apiClient.get('/v1/merchants/me');
      setMerchantName(response.data.businessName);
      setMerchantEmail(response.data.email);
      setApiKey(key);
    } catch (err) {
      authStorage.clearApiKey();
      setApiKey(null);
      setMerchantName(null);
      setMerchantEmail(null);
      throw err;
    }
  };

  useEffect(() => {
    const initAuth = async () => {
      const storedKey = authStorage.getApiKey();
      if (storedKey) {
        try {
          await fetchProfile(storedKey);
        } catch (err) {
          console.error("Failed to re-authenticate on mount", err);
        }
      }
      setIsLoading(false);
    };

    initAuth();
  }, []);

  const login = async (key: string) => {
    setIsLoading(true);
    try {
      await fetchProfile(key);
    } finally {
      setIsLoading(false);
    }
  };

  const logout = () => {
    authStorage.clearApiKey();
    queryClient.clear();
    setApiKey(null);
    setMerchantName(null);
    setMerchantEmail(null);
  };

  return (
    <AuthContext.Provider
      value={{
        apiKey,
        isAuthenticated: !!apiKey,
        merchantName,
        merchantEmail,
        isLoading,
        login,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
};
