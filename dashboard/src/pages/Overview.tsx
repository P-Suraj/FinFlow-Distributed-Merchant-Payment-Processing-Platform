import React, { useMemo } from 'react';
import { useQuery } from '@tanstack/react-query';
import { merchantApi } from '../api/merchant';
import { paymentsApi } from '../api/payments';
import { StatCard, SectionHeader, LoadingSkeleton, ErrorCard } from '../components/Shared';
import { formatCurrency, formatDateTime } from '../lib/formatters';
import { useTheme } from '../contexts/ThemeContext';
import { 
  Wallet, 
  TrendingUp, 
  CheckCircle, 
  XCircle, 
  ArrowUpRight,
  TrendingDown
} from 'lucide-react';
import { 
  AreaChart, 
  Area, 
  XAxis, 
  YAxis, 
  CartesianGrid, 
  Tooltip, 
  ResponsiveContainer,
  BarChart,
  Bar,
  Cell,
  PieChart,
  Pie
} from 'recharts';

export const Overview: React.FC = () => {
  const { isDark } = useTheme();

  // 1. Fetch Merchant profile
  const { 
    data: merchant, 
    isLoading: isMerchantLoading, 
    error: merchantError, 
    refetch: refetchMerchant 
  } = useQuery({
    queryKey: ['merchantProfile'],
    queryFn: merchantApi.getMerchant
  });

  // 2. Fetch recent payments
  const { 
    data: paymentsData, 
    isLoading: isPaymentsLoading, 
    error: paymentsError,
    refetch: refetchPayments 
  } = useQuery({
    queryKey: ['paymentsList', 0, 100], // fetch 100 items to perform stats aggregations
    queryFn: () => paymentsApi.getPayments(0, 100)
  });

  // 3. Compute stats from payments list
  const stats = useMemo(() => {
    if (!paymentsData?.content) return null;

    const list = paymentsData.content;
    const now = new Date();
    const startOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime();

    let todayCount = 0;
    let successCount = 0;
    let failedCount = 0;
    let pendingCount = 0;
    let totalRevenue = 0;

    // Grouping by date for charts
    const revenueByDay: Record<string, number> = {};

    list.forEach(payment => {
      const time = new Date(payment.createdAt).getTime();
      const isToday = time >= startOfToday;
      if (isToday) todayCount++;

      if (payment.status === 'SETTLED') {
        successCount++;
        totalRevenue += payment.amount;

        // Extract date
        const dateStr = new Date(payment.createdAt).toLocaleDateString('en-IN', {
          day: '2-digit',
          month: 'short'
        });
        revenueByDay[dateStr] = (revenueByDay[dateStr] || 0) + payment.amount;
      } else if (payment.status === 'FAILED') {
        failedCount++;
      } else {
        pendingCount++;
      }
    });

    // Formatting revenue trend data
    const trendData = Object.entries(revenueByDay)
      .map(([date, revenue]) => ({ date, revenue }))
      .reverse();

    // Payment distribution by status
    const statusData = [
      { name: 'Successful', value: successCount, color: '#10b981' },
      { name: 'Failed', value: failedCount, color: '#ef4444' },
      { name: 'Pending', value: pendingCount, color: '#f59e0b' }
    ].filter(item => item.value > 0);

    return {
      todayCount,
      successCount,
      failedCount,
      pendingCount,
      totalRevenue,
      trendData: trendData.length > 0 ? trendData : [{ date: 'No Data', revenue: 0 }],
      statusData: statusData.length > 0 ? statusData : [{ name: 'No Data', value: 1, color: '#64748b' }]
    };
  }, [paymentsData]);

  const handleRetryAll = () => {
    refetchMerchant();
    refetchPayments();
  };

  if (isMerchantLoading || isPaymentsLoading) {
    return <LoadingSkeleton />;
  }

  if (merchantError || paymentsError) {
    return (
      <ErrorCard 
        message="Failed to connect to the FinFlow server APIs. Make sure PostgreSQL, Redis, and the backend server are running." 
        onRetry={handleRetryAll}
      />
    );
  }

  const gridColor = isDark ? '#1f2937' : '#f1f5f9';
  const labelColor = isDark ? '#94a3b8' : '#64748b';

  return (
    <div className="space-y-8 animate-fade-in">
      <SectionHeader 
        title="Overview" 
        description={`Welcome back, ${merchant?.businessName || 'Merchant'}`} 
      />

      {/* Stats Summary Cards Grid */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6">
        <StatCard 
          title="Receivable Balance" 
          value={formatCurrency(merchant?.currentBalance || 0)} 
          description="Ready for settlement transfer"
          icon={<Wallet className="h-5 w-5" />}
        />
        <StatCard 
          title="Total Settled Revenue" 
          value={formatCurrency(stats?.totalRevenue || 0)} 
          description="Sum of all settled payments"
          icon={<TrendingUp className="h-5 w-5" />}
        />
        <StatCard 
          title="Today's Payments" 
          value={stats?.todayCount || 0} 
          description="Initiated in the last 24h"
          icon={<ArrowUpRight className="h-5 w-5 text-indigo-500" />}
        />
        <div className="grid grid-cols-2 gap-4">
          <div className="bg-card border border-card-border p-4 rounded-lg flex flex-col justify-between">
            <span className="text-[10px] uppercase font-bold text-muted">Successful</span>
            <div className="flex items-center gap-1.5 mt-2">
              <CheckCircle className="h-4 w-4 text-emerald-500" />
              <span className="text-xl font-bold">{stats?.successCount || 0}</span>
            </div>
          </div>
          <div className="bg-card border border-card-border p-4 rounded-lg flex flex-col justify-between">
            <span className="text-[10px] uppercase font-bold text-muted">Failed</span>
            <div className="flex items-center gap-1.5 mt-2">
              <XCircle className="h-4 w-4 text-rose-500" />
              <span className="text-xl font-bold">{stats?.failedCount || 0}</span>
            </div>
          </div>
        </div>
      </div>

      {/* Charts Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-8">
        {/* Revenue Trend Chart */}
        <div className="lg:col-span-2 bg-card border border-card-border p-6 rounded-lg shadow-sm flex flex-col">
          <h3 className="text-base font-bold text-foreground mb-4">Revenue Trend (INR)</h3>
          <div className="h-80 w-full flex-1">
            <ResponsiveContainer width="100%" height="100%">
              <AreaChart data={stats?.trendData} margin={{ top: 10, right: 10, left: -20, bottom: 0 }}>
                <defs>
                  <linearGradient id="colorRevenue" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="5%" stopColor="#6366f1" stopOpacity={0.2}/>
                    <stop offset="95%" stopColor="#6366f1" stopOpacity={0}/>
                  </linearGradient>
                </defs>
                <CartesianGrid strokeDasharray="3 3" stroke={gridColor} />
                <XAxis dataKey="date" stroke={labelColor} fontSize={11} tickLine={false} />
                <YAxis stroke={labelColor} fontSize={11} tickLine={false} />
                <Tooltip 
                  contentStyle={{ 
                    backgroundColor: isDark ? '#111827' : '#ffffff', 
                    borderColor: isDark ? '#1f2937' : '#e2e8f0',
                    color: isDark ? '#f8fafc' : '#0f172a',
                    borderRadius: '8px'
                  }} 
                />
                <Area type="monotone" dataKey="revenue" stroke="#6366f1" strokeWidth={2} fillOpacity={1} fill="url(#colorRevenue)" />
              </AreaChart>
            </ResponsiveContainer>
          </div>
        </div>

        {/* Status Distribution Pie Chart */}
        <div className="bg-card border border-card-border p-6 rounded-lg shadow-sm flex flex-col">
          <h3 className="text-base font-bold text-foreground mb-4">Payment Status Distribution</h3>
          <div className="h-80 w-full flex-1 flex items-center justify-center relative">
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie
                  data={stats?.statusData}
                  cx="50%"
                  cy="50%"
                  innerRadius={60}
                  outerRadius={80}
                  paddingAngle={4}
                  dataKey="value"
                >
                  {stats?.statusData.map((entry, index) => (
                    <Cell key={`cell-${index}`} fill={entry.color} />
                  ))}
                </Pie>
                <Tooltip 
                  contentStyle={{ 
                    backgroundColor: isDark ? '#111827' : '#ffffff', 
                    borderColor: isDark ? '#1f2937' : '#e2e8f0',
                    color: isDark ? '#f8fafc' : '#0f172a',
                    borderRadius: '8px'
                  }} 
                />
              </PieChart>
            </ResponsiveContainer>
            
            {/* Legend Overlay list */}
            <div className="absolute bottom-4 left-0 right-0 flex justify-center gap-4 text-xs font-semibold">
              {stats?.statusData.map((item, index) => (
                <div key={index} className="flex items-center gap-1.5">
                  <span className="h-3 w-3 rounded-full" style={{ backgroundColor: item.color }} />
                  <span className="text-muted">{item.name} ({item.value})</span>
                </div>
              ))}
            </div>
          </div>
        </div>
      </div>

      {/* Recent Payments Table Card */}
      <div className="bg-card border border-card-border rounded-lg shadow-sm overflow-hidden">
        <div className="px-6 py-4 border-b border-card-border flex justify-between items-center bg-slate-50 dark:bg-slate-900/30">
          <h3 className="text-sm font-bold text-foreground">Recent Transactions</h3>
          <Link to="/payments" className="text-xs font-bold text-primary hover:underline">
            View All Transactions
          </Link>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead>
              <tr className="border-b border-card-border bg-slate-500/5 text-muted font-bold text-xs uppercase tracking-wider">
                <th className="p-4">Payment ID</th>
                <th className="p-4">Amount</th>
                <th className="p-4">Customer Ref</th>
                <th className="p-4">Status</th>
                <th className="p-4">Created Time</th>
              </tr>
            </thead>
            <tbody>
              {paymentsData?.content && paymentsData.content.length > 0 ? (
                paymentsData.content.slice(0, 5).map(payment => (
                  <tr key={payment.id} className="border-b border-card-border last:border-0 hover:bg-slate-500/5 transition-colors">
                    <td className="p-4 font-mono font-bold text-xs text-primary">{payment.id}</td>
                    <td className="p-4 font-bold text-foreground">{formatCurrency(payment.amount, payment.currency)}</td>
                    <td className="p-4 text-muted font-medium">{payment.customerRef || 'N/A'}</td>
                    <td className="p-4">
                      <span className={`inline-flex items-center px-2 py-0.5 rounded-full text-xs font-semibold border ${
                        payment.status === 'SETTLED'
                          ? 'bg-emerald-50 border-emerald-200 text-emerald-800 dark:bg-emerald-950/30 dark:border-emerald-900/50 dark:text-emerald-400'
                          : payment.status === 'FAILED'
                          ? 'bg-rose-50 border-rose-200 text-rose-800 dark:bg-rose-950/30 dark:border-rose-900/50 dark:text-rose-400'
                          : 'bg-amber-50 border-amber-200 text-amber-800 dark:bg-amber-950/30 dark:border-amber-900/50 dark:text-amber-400'
                      }`}>
                        {payment.status}
                      </span>
                    </td>
                    <td className="p-4 text-muted font-medium text-xs">{formatDateTime(payment.createdAt)}</td>
                  </tr>
                ))
              ) : (
                <tr>
                  <td colSpan={5} className="p-8 text-center text-muted font-medium">
                    No transactions executed yet.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};
import { Link as RouterLink } from 'react-router-dom';
// Expose RouterLink helper for page navigation
const Link = RouterLink;
