import React, { useState, useMemo } from 'react';
import { useQuery } from '@tanstack/react-query';
import { ledgerApi } from '../api/ledger';
import { SectionHeader, LoadingSkeleton, ErrorCard } from '../components/Shared';
import { formatCurrency, formatDateTime, truncateId } from '../lib/formatters';
import { useToast } from '../components/Toast';
import { Search, ChevronLeft, ChevronRight, Copy, ArrowUpRight, ArrowDownRight, BookOpen } from 'lucide-react';

export const Ledger: React.FC = () => {
  const toast = useToast();
  
  // Page states
  const [currentPage, setCurrentPage] = useState(0);
  const pageSize = 15;
  const [paymentFilterInput, setPaymentFilterInput] = useState('');
  const [activePaymentFilter, setActivePaymentFilter] = useState('');

  // Fetch paginated double-entry ledger logs
  const {
    data: paginatedLedger,
    isLoading: isLedgerLoading,
    error: ledgerError,
    refetch: refetchLedger
  } = useQuery({
    queryKey: ['ledgerList', activePaymentFilter, currentPage, pageSize],
    queryFn: () => ledgerApi.getLedger(activePaymentFilter || undefined, currentPage, pageSize)
  });

  const handleCopy = (id: string, label: string) => {
    navigator.clipboard.writeText(id);
    toast.success(`${label} copied to clipboard`);
  };

  const handleApplyFilter = (e: React.FormEvent) => {
    e.preventDefault();
    setCurrentPage(0);
    setActivePaymentFilter(paymentFilterInput.trim());
  };

  const handleClearFilter = () => {
    setPaymentFilterInput('');
    setActivePaymentFilter('');
    setCurrentPage(0);
  };

  // Calculate Running Balance client-side for the current viewport list as an educational visual check!
  // In bookkeeping, we display whether the entry is a Debit (inflow/asset increase) or Credit (outflow/liability increase).
  const ledgerLines = useMemo(() => {
    if (!paginatedLedger?.content) return [];
    
    // Sort oldest first in the viewport list to calculate a running sum, then format it
    let sum = 0;
    const sorted = [...paginatedLedger.content].reverse();
    
    const calculated = sorted.map(entry => {
      const isDebit = entry.debitAmount > 0;
      const amount = isDebit ? entry.debitAmount : -entry.creditAmount;
      sum += amount;
      return {
        ...entry,
        runningBalance: sum
      };
    });

    return calculated.reverse(); // return to desc order for rendering
  }, [paginatedLedger]);

  if (isLedgerLoading) {
    return <LoadingSkeleton />;
  }

  if (ledgerError) {
    return (
      <ErrorCard
        message="Failed to retrieve double-entry accounting records. Make sure the database connections are valid."
        onRetry={refetchLedger}
      />
    );
  }

  return (
    <div className="space-y-6 animate-fade-in">
      <SectionHeader 
        title="Double-Entry Ledger" 
        description="Immutable journal ledger checking total system balance reconciliation."
      />

      {/* Filter by Payment ID card */}
      <div className="bg-card border border-card-border p-4 rounded-lg shadow-sm">
        <form onSubmit={handleApplyFilter} className="flex flex-col sm:flex-row gap-4 items-center">
          <div className="flex-1 relative w-full">
            <div className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none text-muted-foreground">
              <Search className="h-4 w-4" />
            </div>
            <input
              type="text"
              value={paymentFilterInput}
              onChange={(e) => setPaymentFilterInput(e.target.value)}
              placeholder="Filter journal entries by Payment UUID..."
              className="block w-full pl-9 pr-3 py-2 bg-secondary/30 border border-card-border rounded-lg focus:outline-none focus:ring-1 focus:ring-primary focus:border-primary text-sm text-foreground placeholder-muted"
            />
          </div>
          
          <div className="flex gap-2 w-full sm:w-auto">
            <button
              type="submit"
              className="flex-1 sm:flex-none px-4 py-2 bg-primary hover:bg-primary/90 text-primary-foreground text-sm font-semibold rounded-lg shadow-sm transition-all"
            >
              Search
            </button>
            {activePaymentFilter && (
              <button
                type="button"
                onClick={handleClearFilter}
                className="flex-1 sm:flex-none px-4 py-2 border border-card-border hover:bg-secondary text-foreground text-sm font-semibold rounded-lg shadow-sm transition-all"
              >
                Clear
              </button>
            )}
          </div>
        </form>
      </div>

      {/* Accounting journal ledger cards table */}
      <div className="bg-card border border-card-border rounded-lg shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead>
              <tr className="border-b border-card-border bg-slate-500/5 text-muted font-bold text-xs uppercase tracking-wider">
                <th className="p-4">Timestamp</th>
                <th className="p-4">Account Type</th>
                <th className="p-4">Account ID</th>
                <th className="p-4">Entry Type</th>
                <th className="p-4 text-right">Debit</th>
                <th className="p-4 text-right">Credit</th>
                <th className="p-4 text-right">Running Sum</th>
                <th className="p-4">Payment UUID</th>
              </tr>
            </thead>
            <tbody>
              {ledgerLines.length > 0 ? (
                ledgerLines.map((entry) => {
                  const isDebit = entry.debitAmount > 0;
                  return (
                    <tr key={entry.id} className="border-b border-card-border last:border-0 hover:bg-slate-500/5 transition-colors font-medium">
                      <td className="p-4 text-muted text-xs whitespace-nowrap">{formatDateTime(entry.createdAt)}</td>
                      <td className="p-4">
                        <span className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-bold border ${
                          entry.accountType === 'MERCHANT'
                            ? 'bg-indigo-50 border-indigo-200 text-indigo-800 dark:bg-indigo-950/20'
                            : entry.accountType === 'WALLET'
                            ? 'bg-teal-50 border-teal-200 text-teal-800 dark:bg-teal-950/20'
                            : 'bg-slate-50 border-slate-300 text-slate-800 dark:bg-slate-900/20'
                        }`}>
                          {entry.accountType}
                        </span>
                      </td>
                      <td className="p-4 font-mono text-xs text-muted" title={entry.accountId}>
                        {truncateId(entry.accountId, 10, 8)}
                      </td>
                      <td className="p-4">
                        {isDebit ? (
                          <span className="flex items-center text-rose-600 dark:text-rose-400 font-bold text-xs">
                            <ArrowUpRight className="h-3.5 w-3.5 mr-1" />
                            DEBIT
                          </span>
                        ) : (
                          <span className="flex items-center text-emerald-600 dark:text-emerald-400 font-bold text-xs">
                            <ArrowDownRight className="h-3.5 w-3.5 mr-1" />
                            CREDIT
                          </span>
                        )}
                      </td>
                      <td className="p-4 text-right font-bold text-rose-600 dark:text-rose-400">
                        {entry.debitAmount > 0 ? formatCurrency(entry.debitAmount) : '-'}
                      </td>
                      <td className="p-4 text-right font-bold text-emerald-600 dark:text-emerald-400">
                        {entry.creditAmount > 0 ? formatCurrency(entry.creditAmount) : '-'}
                      </td>
                      <td className="p-4 text-right text-foreground font-mono text-xs font-bold">
                        {formatCurrency(entry.runningBalance)}
                      </td>
                      <td className="p-4 font-mono text-xs text-primary flex items-center gap-1.5 justify-between">
                        <span>{truncateId(entry.paymentId, 8, 6)}</span>
                        <button
                          onClick={() => handleCopy(entry.paymentId, 'Payment UUID')}
                          className="p-1 rounded hover:bg-secondary text-muted hover:text-foreground transition-colors"
                        >
                          <Copy className="h-3 w-3" />
                        </button>
                      </td>
                    </tr>
                  );
                })
              ) : (
                <tr>
                  <td colSpan={8} className="p-12 text-center text-muted font-medium">
                    No double-entry logs registered.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>

        {/* Paginated indicator */}
        {paginatedLedger && (
          <div className="px-6 py-4 border-t border-card-border flex items-center justify-between bg-slate-500/5">
            <span className="text-xs text-muted font-semibold">
              Showing page {paginatedLedger.pageable.pageNumber + 1} of {paginatedLedger.totalPages || 1}
            </span>
            <div className="flex items-center gap-2">
              <button
                disabled={currentPage === 0}
                onClick={() => setCurrentPage(prev => Math.max(0, prev - 1))}
                className="p-2 border border-card-border bg-card rounded-md hover:bg-secondary text-muted disabled:opacity-40 transition-colors"
              >
                <ChevronLeft className="h-4 w-4" />
              </button>
              <button
                disabled={paginatedLedger.last || paginatedLedger.totalPages <= 1}
                onClick={() => setCurrentPage(prev => prev + 1)}
                className="p-2 border border-card-border bg-card rounded-md hover:bg-secondary text-muted disabled:opacity-40 transition-colors"
              >
                <ChevronRight className="h-4 w-4" />
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
