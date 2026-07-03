export interface Merchant {
  id: string;
  name: string;
  email: string;
  receivableBalance: number;
}

export interface ApiKeyMetadata {
  id: string;
  name: string;
  prefix: string;
  active: boolean;
  createdAt: string;
  expiresAt: string | null;
}

export interface MerchantProfile {
  id: string;
  businessName: string;
  email: string;
  currentBalance: number;
  reserveBalance: number;
  settlementSchedule: string;
  createdAt: string;
  apiKeys: ApiKeyMetadata[];
  webhookCount: number;
}

export interface Wallet {
  id: string;
  merchantId: string;
  customerRef: string;
  balance: number;
  currency: string;
  createdAt: string;
}

export interface Payment {
  id: string;
  amount: number;
  currency: string;
  status: 'PENDING' | 'SETTLED' | 'FAILED';
  paymentMethod: 'WALLET' | 'GATEWAY';
  customerRef: string | null;
  idempotencyKey: string | null;
  createdAt: string;
  settledAt: string | null;
  events?: PaymentEvent[];
}

export interface PaymentEvent {
  id: string;
  fromStatus: string | null;
  toStatus: string;
  description: string;
  createdAt: string;
}

export interface LedgerEntry {
  id: string;
  paymentId: string;
  accountType: 'WALLET' | 'MERCHANT' | 'PLATFORM';
  accountId: string;
  debitAmount: number;
  creditAmount: number;
  createdAt: string;
}

export interface WebhookEndpoint {
  id: string;
  url: string;
  secret: string;
  active: boolean;
  createdAt: string;
}

export interface WebhookDelivery {
  id: string;
  endpointUrl: string;
  eventType: string;
  status: 'SUCCESS' | 'FAILED' | 'PENDING';
  attemptCount: number;
  lastAttemptAt: string;
  responseCode: number | null;
  responseBody: string | null;
  createdAt: string;
}

export interface MetricsSummary {
  paymentThroughput: number;
  averageResponseTime: number;
  errorRate: number;
  rateLimitHits: number;
  settlementQueueDepth: number;
  webhookQueueDepth: number;
  cacheHitRate: number;
  circuitBreakerStatus: string;
}
