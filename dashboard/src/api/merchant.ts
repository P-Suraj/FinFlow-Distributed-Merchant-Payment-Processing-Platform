import apiClient from './client';
import { MerchantProfile, ApiKeyMetadata } from '../types';

export const merchantApi = {
  getMerchant: async (): Promise<MerchantProfile> => {
    const response = await apiClient.get<MerchantProfile>('/v1/merchants/me');
    return response.data;
  },

  createApiKey: async (name: string): Promise<ApiKeyMetadata> => {
    const response = await apiClient.post<ApiKeyMetadata>('/v1/merchants/keys', { name });
    return response.data;
  }
};
