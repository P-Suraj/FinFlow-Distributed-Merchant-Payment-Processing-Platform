import apiClient from './client';
import { Wallet } from '../types';

export const walletsApi = {
  getWallet: async (customerRef: string): Promise<Wallet> => {
    const response = await apiClient.get<Wallet>(`/v1/wallets/${customerRef}`);
    return response.data;
  },

  topUpWallet: async (params: {
    customerRef: string;
    amount: number;
    currency: string;
  }): Promise<Wallet> => {
    const response = await apiClient.post<Wallet>('/v1/wallets/topup', {
      customerRef: params.customerRef,
      amount: params.amount,
      currency: params.currency
    });
    return response.data;
  }
};
