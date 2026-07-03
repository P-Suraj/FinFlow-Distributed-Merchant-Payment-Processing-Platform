import apiClient from './client';
import { Payment } from '../types';

export interface PaginatedPayments {
  content: Payment[];
  pageable: {
    pageNumber: number;
    pageSize: number;
  };
  totalPages: number;
  totalElements: number;
  last: boolean;
}

export const paymentsApi = {
  getPayments: async (page = 0, size = 20): Promise<PaginatedPayments> => {
    const response = await apiClient.get<PaginatedPayments>('/v1/payments', {
      params: { page, size }
    });
    return response.data;
  },

  getPayment: async (id: string): Promise<Payment> => {
    const response = await apiClient.get<Payment>(`/v1/payments/${id}`);
    return response.data;
  },

  createPayment: async (params: {
    amount: number;
    currency: string;
    paymentMethod: 'WALLET' | 'GATEWAY';
    customerRef?: string;
    idempotencyKey?: string;
  }): Promise<Payment> => {
    const headers: Record<String, String> = {};
    if (params.idempotencyKey) {
      headers['Idempotency-Key'] = params.idempotencyKey;
    }
    const response = await apiClient.post<Payment>('/v1/payments', {
      amount: params.amount,
      currency: params.currency,
      paymentMethod: params.paymentMethod,
      customerRef: params.customerRef,
      idempotencyKey: params.idempotencyKey
    }, { headers: headers as any });
    return response.data;
  }
};
