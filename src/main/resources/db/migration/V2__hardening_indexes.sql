-- Indexes for Foreign Keys that are not already indexed
CREATE INDEX IF NOT EXISTS idx_api_keys_merchant_id ON api_keys(merchant_id);
CREATE INDEX IF NOT EXISTS idx_wallets_merchant_id ON wallets(merchant_id);
CREATE INDEX IF NOT EXISTS idx_payments_wallet_id ON payments(wallet_id);
CREATE INDEX IF NOT EXISTS idx_webhook_endpoints_merchant_id ON webhook_endpoints(merchant_id);
CREATE INDEX IF NOT EXISTS idx_webhook_deliveries_endpoint_id ON webhook_deliveries(endpoint_id);
CREATE INDEX IF NOT EXISTS idx_webhook_deliveries_payment_id ON webhook_deliveries(payment_id);

-- Check Constraints to guarantee financial consistency
ALTER TABLE merchants ADD CONSTRAINT chk_merchants_receivable_balance CHECK (receivable_balance >= 0.0000);
ALTER TABLE wallets ADD CONSTRAINT chk_wallets_pre_funded_balance CHECK (pre_funded_balance >= 0.0000);
ALTER TABLE platform_accounts ADD CONSTRAINT chk_platform_accounts_balance CHECK (balance >= 0.0000);
ALTER TABLE payments ADD CONSTRAINT chk_payments_amount CHECK (amount > 0.0000);

ALTER TABLE ledger_entries ADD CONSTRAINT chk_ledger_entries_non_negative_debit CHECK (debit_amount >= 0.0000);
ALTER TABLE ledger_entries ADD CONSTRAINT chk_ledger_entries_non_negative_credit CHECK (credit_amount >= 0.0000);
ALTER TABLE ledger_entries ADD CONSTRAINT chk_ledger_entries_not_both_zero CHECK (debit_amount > 0.0000 OR credit_amount > 0.0000);
ALTER TABLE ledger_entries ADD CONSTRAINT chk_ledger_entries_one_must_be_zero CHECK (debit_amount = 0.0000 OR credit_amount = 0.0000);
