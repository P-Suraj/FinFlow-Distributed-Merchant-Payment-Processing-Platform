import axios from 'axios';
import { authStorage } from '../auth/authStorage';

const apiClient = axios.create({
  // In development, Vite proxy routes "/api" to the backend server.
  // In production, Nginx routes "/api" to the backend container.
  baseURL: '/api',
  headers: {
    'Content-Type': 'application/json',
  },
});

apiClient.interceptors.request.use(
  (config) => {
    const apiKey = authStorage.getApiKey();
    if (apiKey) {
      config.headers['X-API-KEY'] = apiKey;
    }
    return config;
  },
  (error) => {
    return Promise.reject(error);
  }
);

export default apiClient;
