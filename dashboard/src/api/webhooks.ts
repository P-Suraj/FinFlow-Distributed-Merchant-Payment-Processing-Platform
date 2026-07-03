import apiClient from './client';
import { WebhookEndpoint, WebhookDelivery } from '../types';

export const webhooksApi = {
  getEndpoints: async (): Promise<WebhookEndpoint[]> => {
    const response = await apiClient.get<WebhookEndpoint[]>('/v1/webhooks');
    return response.data;
  },

  createEndpoint: async (params: { url: string; secret: string }): Promise<WebhookEndpoint> => {
    const response = await apiClient.post<WebhookEndpoint>('/v1/webhooks', {
      url: params.url,
      secret: params.secret
    });
    return response.data;
  },

  getDeliveries: async (paymentId: string): Promise<WebhookDelivery[]> => {
    const response = await apiClient.get<WebhookDelivery[]>(`/v1/webhooks/deliveries/${paymentId}`);
    return response.data;
  }
};
