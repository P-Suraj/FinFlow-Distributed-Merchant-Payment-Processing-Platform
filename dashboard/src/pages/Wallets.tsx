import React, { useState } from 'react';
import { useQuery, useMutation } from '@tanstack/react-query';
import { walletsApi } from '../api/wallets';
import { SectionHeader, StatCard } from '../components/Shared';
import { formatCurrency, formatDateTime } from '../lib/formatters';
import { useToast } from '../components/Toast';
import { Search, PlusCircle, User, Wallet, History, Sparkles } from 'lucide-react';

export const Wallets: React.FC = () => {
  const toast = useToast();

  // Search customer wallet state
  const [searchRef, setSearchRef] = useState('');
  const [activeSearchRef, setActiveSearchRef] = useState('');

  // Top up form state
  const [topUpCustomer, setTopUpCustomer] = useState('');
  const [topUpAmount, setTopUpAmount] = useState('');
  const [topUpCurrency, setTopUpCurrency] = useState('INR');
  const [isToppingUp, setIsToppingUp] = useState(false);

  // 1. Query customer wallet details
  const {
    data: wallet,
    isLoading: isWalletLoading,
    error: walletError,
    refetch: refetchWallet
  } = useQuery({
    queryKey: ['customerWallet', activeSearchRef],
    queryFn: () => walletsApi.getWallet(activeSearchRef),
    enabled: !!activeSearchRef,
    retry: false
  });

  const handleSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!searchRef.trim()) {
      toast.error('Customer reference is required');
      return;
    }
    setActiveSearchRef(searchRef.trim());
  };

  // 2. Mutate to top up customer wallet balance
  const handleTopUpSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!topUpCustomer.trim() || !topUpAmount) {
      toast.error('Customer reference and amount are required');
      return;
    }

    const amount = parseFloat(topUpAmount);
    if (isNaN(amount) || amount <= 0) {
      toast.error('Please enter a valid positive amount');
      return;
    }

    setIsToppingUp(true);
    try {
      await walletsApi.topUpWallet({
        customerRef: topUpCustomer.trim(),
        amount: amount,
        currency: topUpCurrency
      });
      
      toast.success(`Funded ${formatCurrency(amount, topUpCurrency)} successfully to ${topUpCustomer}`);
      
      // If we are currently viewing this customer's wallet, refresh it
      if (activeSearchRef.toLowerCase() === topUpCustomer.trim().toLowerCase()) {
        refetchWallet();
      }

      // Reset form
      setTopUpAmount('');
    } catch (err: any) {
      toast.error(err.response?.data?.detail || 'Top-up transaction failed');
    } finally {
      setIsToppingUp(false);
    }
  };

  return (
    <div className="space-y-8 animate-fade-in">
      <SectionHeader 
        title="Stored-Value Wallets" 
        description="Query customer wallet pre-funded balances and initiate top-up credits."
      />

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-8">
        {/* Left column: Search and balance card */}
        <div className="lg:col-span-2 space-y-6">
          {/* Query Form Card */}
          <div className="bg-card border border-card-border p-6 rounded-lg shadow-sm space-y-4">
            <h3 className="text-sm font-bold text-foreground flex items-center gap-2">
              <Search className="h-4 w-4 text-primary" />
              Query Customer Balance
            </h3>
            
            <form onSubmit={handleSearchSubmit} className="flex gap-4">
              <input
                type="text"
                value={searchRef}
                onChange={(e) => setSearchRef(e.target.value)}
                placeholder="Enter customer reference (e.g. student_007@college.edu)..."
                className="flex-1 px-4 py-2 bg-secondary/30 border border-card-border rounded-lg focus:outline-none focus:ring-1 focus:ring-primary focus:border-primary text-sm text-foreground placeholder-muted"
              />
              <button
                type="submit"
                className="px-5 py-2 bg-primary hover:bg-primary/90 text-primary-foreground text-sm font-semibold rounded-lg shadow-sm transition-all"
              >
                Search
              </button>
            </form>

            {/* Wallet Query results state display */}
            {activeSearchRef && (
              <div className="pt-4 border-t border-card-border">
                {isWalletLoading ? (
                  <div className="h-28 bg-muted/10 rounded-lg animate-pulse" />
                ) : walletError ? (
                  <div className="p-4 bg-slate-500/5 text-muted border border-card-border rounded-lg text-sm text-center font-medium">
                    No active wallet profile found for reference "<strong>{activeSearchRef}</strong>".
                  </div>
                ) : wallet ? (
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-6">
                    <StatCard 
                      title="Pre-Funded Balance" 
                      value={formatCurrency(wallet.balance, wallet.currency)} 
                      description={`Scoped to Customer Ref`}
                      icon={<Wallet className="h-5 w-5" />}
                    />
                    <div className="bg-card border border-card-border p-6 rounded-lg flex flex-col justify-between">
                      <div className="flex justify-between text-xs font-bold uppercase tracking-wider text-muted">
                        <span>Details</span>
                        <Sparkles className="h-4 w-4 text-indigo-500" />
                      </div>
                      <div className="space-y-1.5 mt-4 text-xs font-medium">
                        <div className="flex justify-between">
                          <span className="text-muted">Customer</span>
                          <span className="text-foreground">{wallet.customerRef}</span>
                        </div>
                        <div className="flex justify-between">
                          <span className="text-muted">Currency</span>
                          <span className="text-foreground font-bold">{wallet.currency}</span>
                        </div>
                        <div className="flex justify-between">
                          <span className="text-muted">Created At</span>
                          <span className="text-muted">{formatDateTime(wallet.createdAt)}</span>
                        </div>
                      </div>
                    </div>
                  </div>
                ) : null}
              </div>
            )}
          </div>
        </div>

        {/* Right column: Top-up Form card */}
        <div className="bg-card border border-card-border p-6 rounded-lg shadow-sm h-fit">
          <h3 className="text-sm font-bold text-foreground flex items-center gap-2 mb-6">
            <PlusCircle className="h-4 w-4 text-primary" />
            Top-up Wallet Balance
          </h3>

          <form onSubmit={handleTopUpSubmit} className="space-y-4">
            <div>
              <label className="block text-xs font-bold text-muted uppercase tracking-wider mb-2">
                Customer Reference
              </label>
              <input
                type="text"
                required
                value={topUpCustomer}
                onChange={(e) => setTopUpCustomer(e.target.value)}
                placeholder="student_007@college.edu"
                className="w-full px-4 py-2 bg-secondary/30 border border-card-border rounded-lg focus:outline-none focus:ring-1 focus:ring-primary focus:border-primary text-sm text-foreground placeholder-muted"
              />
            </div>

            <div className="grid grid-cols-3 gap-3">
              <div className="col-span-2">
                <label className="block text-xs font-bold text-muted uppercase tracking-wider mb-2">
                  Amount
                </label>
                <input
                  type="number"
                  step="0.01"
                  required
                  value={topUpAmount}
                  onChange={(e) => setTopUpAmount(e.target.value)}
                  placeholder="100.00"
                  className="w-full px-4 py-2 bg-secondary/30 border border-card-border rounded-lg focus:outline-none focus:ring-1 focus:ring-primary focus:border-primary text-sm text-foreground placeholder-muted font-mono"
                />
              </div>
              <div>
                <label className="block text-xs font-bold text-muted uppercase tracking-wider mb-2">
                  Currency
                </label>
                <select
                  value={topUpCurrency}
                  onChange={(e) => setTopUpCurrency(e.target.value)}
                  className="w-full px-3 py-2 bg-secondary/30 border border-card-border rounded-lg focus:outline-none focus:ring-1 focus:ring-primary focus:border-primary text-sm text-foreground cursor-pointer"
                >
                  <option value="INR">INR</option>
                  <option value="USD">USD</option>
                  <option value="EUR">EUR</option>
                </select>
              </div>
            </div>

            <button
              type="submit"
              disabled={isToppingUp}
              className="w-full flex items-center justify-center gap-2 mt-4 py-2 px-4 bg-primary hover:bg-primary/90 text-primary-foreground text-sm font-semibold rounded-lg shadow-sm disabled:opacity-50 transition-all"
            >
              {isToppingUp ? (
                <span className="inline-block h-4 w-4 border-2 border-white border-t-transparent rounded-full animate-spin" />
              ) : (
                'Credit Balance'
              )}
            </button>
          </form>
        </div>
      </div>
    </div>
  );
};
