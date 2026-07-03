import React, { useState, useMemo } from 'react';
import { useQuery } from '@tanstack/react-query';
import { paymentsApi } from '../api/payments';
import { ledgerApi } from '../api/ledger';
import { webhooksApi } from '../api/webhooks';
import { SectionHeader, StatusBadge, LoadingSkeleton, ErrorCard } from '../components/Shared';
import { Drawer } from '../components/Drawer';
import { formatCurrency, formatDateTime, truncateId } from '../lib/formatters';
import { useToast } from '../components/Toast';
import { Search, Copy, Download, SlidersHorizontal, Calendar, ArrowUpDown, ChevronLeft, ChevronRight, FileJson } from 'lucide-react';
import { Payment, LedgerEntry, WebhookDelivery } from '../types';

export const Payments: React.FC = () => {
  const toast = useToast();
  
  // Page state
  const [currentPage, setCurrentPage] = useState(0);
  const pageSize = 15;

  // Search & Filter state
  const [searchQuery, setSearchQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [methodFilter, setMethodFilter] = useState<string>('ALL');

  // Drawer details state
  const [selectedPayment, setSelectedPayment] = useState<Payment | null>(null);
  
  // Fetch paginated payments list
  const {
    data: paginatedPayments,
    isLoading: isPaymentsLoading,
    error: paymentsError,
    refetch: refetchPayments
  } = useQuery({
    queryKey: ['paymentsList', currentPage, pageSize],
    queryFn: () => paymentsApi.getPayments(currentPage, pageSize)
  });

  // Query ledger entries for the selected drawer payment
  const {
    data: selectedLedger,
    isLoading: isLedgerLoading
  } = useQuery({
    queryKey: ['paymentLedger', selectedPayment?.id],
    queryFn: () => ledgerApi.getLedger(selectedPayment?.id),
    enabled: !!selectedPayment?.id
  });

  // Query webhook delivery logs for the selected drawer payment
  const {
    data: selectedWebhooks,
    isLoading: isWebhooksLoading
  } = useQuery({
    queryKey: ['paymentWebhooks', selectedPayment?.id],
    queryFn: () => webhooksApi.getDeliveries(selectedPayment!.id),
    enabled: !!selectedPayment?.id
  });

  // Filters computed client-side for immediate responsive typing search experience!
  const filteredPayments = useMemo(() => {
    if (!paginatedPayments?.content) return [];
    
    return paginatedPayments.content.filter(payment => {
      // 1. Search Query filter (ID or customer reference)
      const matchesSearch = 
        payment.id.toLowerCase().includes(searchQuery.toLowerCase()) ||
        (payment.customerRef && payment.customerRef.toLowerCase().includes(searchQuery.toLowerCase()));

      // 2. Status filter
      const matchesStatus = statusFilter === 'ALL' || payment.status === statusFilter;

      // 3. Method filter
      const matchesMethod = methodFilter === 'ALL' || payment.paymentMethod === methodFilter;

      return matchesSearch && matchesStatus && matchesMethod;
    });
  }, [paginatedPayments, searchQuery, statusFilter, methodFilter]);

  const handleCopy = (id: string, label: string) => {
    navigator.clipboard.writeText(id);
    toast.success(`${label} copied to clipboard`);
  };

  // CSV Export utility
  const handleExportCSV = () => {
    if (filteredPayments.length === 0) {
      toast.error('No payments available to export');
      return;
    }

    const headers = ['Payment ID', 'Amount', 'Currency', 'Status', 'Payment Method', 'Customer Ref', 'Created At', 'Settled At'];
    const rows = filteredPayments.map(p => [
      p.id,
      p.amount,
      p.currency,
      p.status,
      p.paymentMethod,
      p.customerRef || '',
      p.createdAt,
      p.settledAt || ''
    ]);

    const csvContent = 
      "data:text/csv;charset=utf-8," + 
      [headers.join(','), ...rows.map(e => e.join(','))].join('\n');

    const encodedUri = encodeURI(csvContent);
    const link = document.createElement("a");
    link.setAttribute("href", encodedUri);
    link.setAttribute("download", `finflow_payments_export_${Date.now()}.csv`);
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    toast.success('CSV export file downloaded');
  };

  if (isPaymentsLoading) {
    return <LoadingSkeleton />;
  }

  if (paymentsError) {
    return (
      <ErrorCard 
        message="Failed to fetch payments records. Make sure the server APIs are online."
        onRetry={refetchPayments}
      />
    );
  }

  return (
    <div className="space-y-6 animate-fade-in">
      <SectionHeader 
        title="Payments" 
        description="Search, filter, and audit all merchant transactions."
        actions={
          <button
            onClick={handleExportCSV}
            className="inline-flex items-center gap-2 px-4 py-2 border border-card-border text-sm font-semibold rounded-lg bg-card hover:bg-secondary text-foreground shadow-sm transition-all"
          >
            <Download className="h-4 w-4" />
            Export CSV
          </button>
        }
      />

      {/* Filter and Search Bar Controls Card */}
      <div className="bg-card border border-card-border p-4 rounded-lg shadow-sm grid grid-cols-1 md:grid-cols-4 gap-4 items-center">
        {/* Search */}
        <div className="md:col-span-2 relative rounded-md">
          <div className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none text-muted-foreground">
            <Search className="h-4 w-4" />
          </div>
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Search by Payment ID or Customer Ref..."
            className="block w-full pl-9 pr-3 py-2 bg-secondary/30 border border-card-border rounded-lg focus:outline-none focus:ring-1 focus:ring-primary focus:border-primary text-sm text-foreground placeholder-muted"
          />
        </div>

        {/* Status Filter */}
        <div className="relative">
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="block w-full pl-3 pr-8 py-2 bg-secondary/30 border border-card-border rounded-lg focus:outline-none focus:ring-1 focus:ring-primary focus:border-primary text-sm text-foreground appearance-none cursor-pointer"
          >
            <option value="ALL">All Statuses</option>
            <option value="PENDING">Pending</option>
            <option value="SETTLED">Settled</option>
            <option value="FAILED">Failed</option>
          </select>
        </div>

        {/* Method Filter */}
        <div>
          <select
            value={methodFilter}
            onChange={(e) => setMethodFilter(e.target.value)}
            className="block w-full pl-3 pr-8 py-2 bg-secondary/30 border border-card-border rounded-lg focus:outline-none focus:ring-1 focus:ring-primary focus:border-primary text-sm text-foreground appearance-none cursor-pointer"
          >
            <option value="ALL">All Methods</option>
            <option value="WALLET">Wallet</option>
            <option value="GATEWAY">External Gateway</option>
          </select>
        </div>
      </div>

      {/* Payments Table Card */}
      <div className="bg-card border border-card-border rounded-lg shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead>
              <tr className="border-b border-card-border bg-slate-500/5 text-muted font-bold text-xs uppercase tracking-wider">
                <th className="p-4">Payment ID</th>
                <th className="p-4">Amount</th>
                <th className="p-4">Method</th>
                <th className="p-4">Customer Ref</th>
                <th className="p-4">Status</th>
                <th className="p-4">Created Time</th>
                <th className="p-4 text-right">Actions</th>
              </tr>
            </thead>
            <tbody>
              {filteredPayments.length > 0 ? (
                filteredPayments.map(payment => (
                  <tr 
                    key={payment.id} 
                    className="border-b border-card-border last:border-0 hover:bg-slate-500/5 transition-colors cursor-pointer"
                    onClick={() => setSelectedPayment(payment)}
                  >
                    <td className="p-4 font-mono font-bold text-xs text-primary flex items-center gap-1.5" onClick={(e) => e.stopPropagation()}>
                      <span>{truncateId(payment.id, 12, 8)}</span>
                      <button 
                        onClick={() => handleCopy(payment.id, 'Payment ID')}
                        className="p-1 rounded hover:bg-secondary text-muted hover:text-foreground transition-colors"
                      >
                        <Copy className="h-3 w-3" />
                      </button>
                    </td>
                    <td className="p-4 font-bold text-foreground">{formatCurrency(payment.amount, payment.currency)}</td>
                    <td className="p-4 text-muted font-medium text-xs">{payment.paymentMethod}</td>
                    <td className="p-4 text-muted font-medium">{payment.customerRef || 'N/A'}</td>
                    <td className="p-4">
                      <StatusBadge status={payment.status} />
                    </td>
                    <td className="p-4 text-muted font-medium text-xs">{formatDateTime(payment.createdAt)}</td>
                    <td className="p-4 text-right" onClick={(e) => e.stopPropagation()}>
                      <button
                        onClick={() => setSelectedPayment(payment)}
                        className="text-xs font-bold text-primary hover:underline px-2.5 py-1 rounded bg-primary/10 hover:bg-primary/20 transition-all"
                      >
                        Inspect
                      </button>
                    </td>
                  </tr>
                ))
              ) : (
                <tr>
                  <td colSpan={7} className="p-12 text-center text-muted font-medium">
                    No transactions match the search filters.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>

        {/* Server-side Pagination panel */}
        {paginatedPayments && (
          <div className="px-6 py-4 border-t border-card-border flex items-center justify-between bg-slate-500/5">
            <span className="text-xs text-muted font-semibold">
              Showing page {paginatedPayments.pageable.pageNumber + 1} of {paginatedPayments.totalPages || 1}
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
                disabled={paginatedPayments.last || paginatedPayments.totalPages <= 1}
                onClick={() => setCurrentPage(prev => prev + 1)}
                className="p-2 border border-card-border bg-card rounded-md hover:bg-secondary text-muted disabled:opacity-40 transition-colors"
              >
                <ChevronRight className="h-4 w-4" />
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Slide-over Audit details Drawer */}
      <Drawer
        isOpen={!!selectedPayment}
        onClose={() => setSelectedPayment(null)}
        title="Transaction Ledger Audit"
      >
        {selectedPayment && (
          <div className="space-y-6 text-sm text-foreground">
            {/* Summary block */}
            <div className="flex justify-between items-center bg-secondary/50 p-4 border border-card-border rounded-xl">
              <div>
                <span className="text-[10px] uppercase font-bold text-muted">Amount Checked</span>
                <p className="text-xl font-bold">{formatCurrency(selectedPayment.amount, selectedPayment.currency)}</p>
              </div>
              <div className="text-right">
                <span className="text-[10px] uppercase font-bold text-muted">Status</span>
                <div>
                  <StatusBadge status={selectedPayment.status} />
                </div>
              </div>
            </div>

            {/* Complete Payment Details */}
            <div className="space-y-3">
              <h3 className="text-xs font-bold uppercase tracking-wider text-muted border-b border-card-border pb-1">Payment Information</h3>
              <div className="grid grid-cols-2 gap-y-2.5 gap-x-4 text-xs font-medium">
                <span className="text-muted">Payment UUID</span>
                <span className="font-mono text-foreground font-bold flex items-center gap-1.5 justify-end">
                  {selectedPayment.id}
                  <button onClick={() => handleCopy(selectedPayment.id, 'Payment ID')} className="p-1 text-muted hover:text-foreground">
                    <Copy className="h-3 w-3" />
                  </button>
                </span>

                <span className="text-muted">Payment Method</span>
                <span className="text-right">{selectedPayment.paymentMethod}</span>

                <span className="text-muted">Customer Reference</span>
                <span className="text-right font-mono text-primary font-bold">{selectedPayment.customerRef || 'N/A'}</span>

                <span className="text-muted">Idempotency Key</span>
                <span className="text-right font-mono text-slate-500">{selectedPayment.idempotencyKey || 'N/A'}</span>

                <span className="text-muted">Created Timestamp</span>
                <span className="text-right">{formatDateTime(selectedPayment.createdAt)}</span>

                <span className="text-muted">Settled Timestamp</span>
                <span className="text-right">{formatDateTime(selectedPayment.settledAt)}</span>
              </div>
            </div>

            {/* Lifecycle Timeline */}
            <div className="space-y-3">
              <h3 className="text-xs font-bold uppercase tracking-wider text-muted border-b border-card-border pb-1">Lifecycle Events</h3>
              {selectedPayment.events && selectedPayment.events.length > 0 ? (
                <div className="space-y-3 relative pl-4 border-l border-card-border ml-2 text-xs font-medium">
                  {selectedPayment.events.map((event, idx) => (
                    <div key={event.id} className="relative">
                      {/* Node point */}
                      <span className="absolute -left-[21px] top-1.5 h-2 w-2 rounded-full bg-primary" />
                      <div className="flex justify-between">
                        <span className="font-bold text-foreground">{event.toStatus}</span>
                        <span className="text-[10px] text-muted">{formatDateTime(event.createdAt)}</span>
                      </div>
                      <p className="text-muted mt-0.5">{event.description}</p>
                    </div>
                  ))}
                </div>
              ) : (
                <p className="text-xs text-muted font-medium italic">No status events registered.</p>
              )}
            </div>

            {/* Double-Entry Ledger Bookkeeping Posting Logs */}
            <div className="space-y-3">
              <h3 className="text-xs font-bold uppercase tracking-wider text-muted border-b border-card-border pb-1">Ledger Bookkeeping Postings</h3>
              {isLedgerLoading ? (
                <div className="h-10 bg-muted/10 rounded animate-pulse" />
              ) : selectedLedger?.content && selectedLedger.content.length > 0 ? (
                <div className="border border-card-border rounded-lg overflow-hidden bg-card text-xs">
                  <table className="w-full text-left">
                    <thead>
                      <tr className="bg-secondary/50 font-bold border-b border-card-border text-muted">
                        <th className="p-2">Account Type</th>
                        <th className="p-2">Account ID</th>
                        <th className="p-2 text-right">Debit</th>
                        <th className="p-2 text-right">Credit</th>
                      </tr>
                    </thead>
                    <tbody>
                      {selectedLedger.content.map((entry: LedgerEntry) => (
                        <tr key={entry.id} className="border-b border-card-border last:border-0 font-medium">
                          <td className="p-2 uppercase font-bold text-slate-500">{entry.accountType}</td>
                          <td className="p-2 font-mono text-[10px] text-slate-400">{truncateId(entry.accountId, 6, 4)}</td>
                          <td className="p-2 text-right text-rose-600 dark:text-rose-400 font-bold">
                            {entry.debitAmount > 0 ? formatCurrency(entry.debitAmount, selectedPayment.currency) : '-'}
                          </td>
                          <td className="p-2 text-right text-emerald-600 dark:text-emerald-400 font-bold">
                            {entry.creditAmount > 0 ? formatCurrency(entry.creditAmount, selectedPayment.currency) : '-'}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ) : (
                <p className="text-xs text-muted font-medium italic">No ledger double-entry lines posted for this payment.</p>
              )}
            </div>

            {/* Webhook Delivery Hist logs */}
            <div className="space-y-3">
              <h3 className="text-xs font-bold uppercase tracking-wider text-muted border-b border-card-border pb-1">Webhook Dispatch History</h3>
              {isWebhooksLoading ? (
                <div className="h-10 bg-muted/10 rounded animate-pulse" />
              ) : selectedWebhooks && selectedWebhooks.length > 0 ? (
                <div className="space-y-2">
                  {selectedWebhooks.map((delivery: WebhookDelivery) => (
                    <div key={delivery.id} className="p-3 border border-card-border rounded-lg bg-card text-xs font-medium space-y-1">
                      <div className="flex justify-between items-center">
                        <span className="text-[10px] font-bold text-primary truncate max-w-[200px]">{delivery.endpointUrl}</span>
                        <span className={`px-1.5 py-0.5 rounded text-[10px] font-bold border ${
                          delivery.status === 'SUCCESS' 
                            ? 'bg-emerald-50 border-emerald-200 text-emerald-700 dark:bg-emerald-950/20' 
                            : 'bg-rose-50 border-rose-200 text-rose-700 dark:bg-rose-950/20'
                        }`}>
                          {delivery.status}
                        </span>
                      </div>
                      <div className="flex justify-between text-muted text-[10px]">
                        <span>Response Code: <strong className="text-foreground">{delivery.responseCode || 'N/A'}</strong></span>
                        <span>Attempts: <strong className="text-foreground">{delivery.attemptCount}</strong></span>
                        <span>Time: <strong>{formatDateTime(delivery.lastAttemptAt)}</strong></span>
                      </div>
                    </div>
                  ))}
                </div>
              ) : (
                <p className="text-xs text-muted font-medium italic">No webhook callbacks triggered for this transaction.</p>
              )}
            </div>
          </div>
        )}
      </Drawer>
    </div>
  );
};
