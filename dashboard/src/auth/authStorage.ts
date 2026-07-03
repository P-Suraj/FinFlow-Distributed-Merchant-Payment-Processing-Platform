const KEY_API_KEY = 'finflow_api_key';

export const authStorage = {
  getApiKey(): string | null {
    return import.meta.env.VITE_MERCHANT_API_KEY || localStorage.getItem(KEY_API_KEY);
  },

  setApiKey(key: string): void {
    localStorage.setItem(KEY_API_KEY, key);
  },

  clearApiKey(): void {
    localStorage.removeItem(KEY_API_KEY);
  }
};
