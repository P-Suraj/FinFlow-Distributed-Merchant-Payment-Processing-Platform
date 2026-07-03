import apiClient from './client';
import { LedgerEntry } from '../types';

export interface PaginatedLedger {
  content: LedgerEntry[];
  pageable: {
    pageNumber: number;
    pageSize: number;
  };
  totalPages: number;
  totalElements: number;
  last: boolean;
}

export const ledgerApi = {
  getLedger: async (paymentId?: string, page = 0, size = 20): Promise<PaginatedLedger> => {
    const params: Record<string, any> = { page, size };
    if (paymentId) {
      params.paymentId = paymentId;
    }
    const response = await apiClient.get<PaginatedLedger>('/v1/ledger', { params });
    return response.data;
  }
};
