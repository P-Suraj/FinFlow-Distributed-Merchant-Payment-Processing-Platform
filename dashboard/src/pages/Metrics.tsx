import React, { useState, useEffect } from 'react';
import { useQuery } from '@tanstack/react-query';
import { metricsApi, ActuatorHealthResponse } from '../api/metrics';
import { SectionHeader, StatCard, StatusBadge } from '../components/Shared';
import { useTheme } from '../contexts/ThemeContext';
import { useAuth } from '../auth/useAuth';
import { Activity, ShieldAlert, Cpu, Heart, CheckCircle2, AlertTriangle, Layers } from 'lucide-react';
import { ResponsiveContainer, LineChart, Line, XAxis, YAxis, CartesianGrid, Tooltip } from 'recharts';

interface MetricHistoryPoint {
  time: string;
  throughput: number;
  queueDepth: number;
  rateLimitHits: number;
}

export const Metrics: React.FC = () => {
  const { isDark } = useTheme();
  const { isAuthenticated } = useAuth();

  // Polling history state for real-time Prometheus-like graph
  const [history, setHistory] = useState<MetricHistoryPoint[]>([]);

  // 1. Fetch Actuator Health (automatically pauses if tab is hidden/inactive)
  const {
    data: health,
    isLoading: isHealthLoading
  } = useQuery({
    queryKey: ['actuatorHealth'],
    queryFn: metricsApi.getHealth,
    refetchInterval: 5000,
    enabled: isAuthenticated
  });

  // 2. Fetch Micrometer metrics dynamically using React Query refetchInterval
  const { data: throughput = 0 } = useQuery({
    queryKey: ['metric_payment_created_total'],
    queryFn: () => metricsApi.getMetric('payment_created_total'),
    refetchInterval: 5000,
    enabled: isAuthenticated
  });

  const { data: queueDepth = 0 } = useQuery({
    queryKey: ['metric_rabbitmq_queue_depth'],
    queryFn: () => metricsApi.getMetric('rabbitmq_queue_depth'),
    refetchInterval: 5000,
    enabled: isAuthenticated
  });

  const { data: rateLimitHits = 0 } = useQuery({
    queryKey: ['metric_rate_limit_hits_total'],
    queryFn: () => metricsApi.getMetric('rate_limit_hits_total'),
    refetchInterval: 5000,
    enabled: isAuthenticated
  });

  const { data: settlementSuccess = 0 } = useQuery({
    queryKey: ['metric_settlement_success_total'],
    queryFn: () => metricsApi.getMetric('settlement_success_total'),
    refetchInterval: 5000,
    enabled: isAuthenticated
  });

  // Synchronize history rolling states based on React Query dynamic polls
  useEffect(() => {
    if (!isAuthenticated) {
      setHistory([]);
      return;
    }
    
    const nowStr = new Date().toLocaleTimeString('en-IN', { hour12: false });
    setHistory(prev => {
      const next = [...prev, {
        time: nowStr,
        throughput,
        queueDepth,
        rateLimitHits
      }];
      if (next.length > 12) next.shift();
      return next;
    });
  }, [throughput, queueDepth, rateLimitHits, isAuthenticated]);

  const gridColor = isDark ? '#1f2937' : '#f1f5f9';
  const labelColor = isDark ? '#94a3b8' : '#64748b';

  return (
    <div className="space-y-8 animate-fade-in">
      <SectionHeader
        title="Server Observability"
        description="Live diagnostics telemetry directly from Spring Boot Actuator and Prometheus Micrometer registry."
      />

      {/* Health Status Block */}
      <div className="bg-card border border-card-border p-6 rounded-lg shadow-sm">
        <h3 className="text-sm font-bold text-foreground flex items-center gap-2 mb-6 border-b border-card-border pb-3">
          <Heart className="h-4 w-4 text-rose-500 animate-pulse" />
          Component Health Registry
        </h3>

        {isHealthLoading ? (
          <div className="h-16 bg-muted/10 rounded animate-pulse" />
        ) : (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6">
            <div className="p-4 border border-card-border rounded-lg flex items-center justify-between bg-secondary/20">
              <span className="text-xs font-bold text-muted">PostgreSQL Database</span>
              <span className={`inline-flex items-center gap-1 text-xs font-bold ${health?.components?.db?.status === 'UP' ? 'text-emerald-600' : 'text-rose-600'}`}>
                {health?.components?.db?.status === 'UP' ? <CheckCircle2 className="h-4 w-4" /> : <AlertTriangle className="h-4 w-4" />}
                {health?.components?.db?.status || 'UNKNOWN'}
              </span>
            </div>

            <div className="p-4 border border-card-border rounded-lg flex items-center justify-between bg-secondary/20">
              <span className="text-xs font-bold text-muted">Redis Cache & Locks</span>
              <span className={`inline-flex items-center gap-1 text-xs font-bold ${health?.components?.redis?.status === 'UP' ? 'text-emerald-600' : 'text-rose-600'}`}>
                {health?.components?.redis?.status === 'UP' ? <CheckCircle2 className="h-4 w-4" /> : <AlertTriangle className="h-4 w-4" />}
                {health?.components?.redis?.status || 'UNKNOWN'}
              </span>
            </div>

            <div className="p-4 border border-card-border rounded-lg flex items-center justify-between bg-secondary/20">
              <span className="text-xs font-bold text-muted">RabbitMQ Event Broker</span>
              <span className={`inline-flex items-center gap-1 text-xs font-bold ${health?.components?.rabbit?.status === 'UP' ? 'text-emerald-600' : 'text-rose-600'}`}>
                {health?.components?.rabbit?.status === 'UP' ? <CheckCircle2 className="h-4 w-4" /> : <AlertTriangle className="h-4 w-4" />}
                {health?.components?.rabbit?.status || 'UNKNOWN'}
              </span>
            </div>

            <div className="p-4 border border-card-border rounded-lg flex items-center justify-between bg-secondary/20">
              <span className="text-xs font-bold text-muted">System Micro-service</span>
              <span className={`inline-flex items-center gap-1 text-xs font-bold ${health?.status === 'UP' ? 'text-emerald-600' : 'text-rose-600'}`}>
                {health?.status === 'UP' ? <CheckCircle2 className="h-4 w-4" /> : <AlertTriangle className="h-4 w-4" />}
                {health?.status || 'UP'}
              </span>
            </div>
          </div>
        )}
      </div>

      {/* Operational stats cards */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6">
        <StatCard 
          title="Total Transactions" 
          value={throughput} 
          description="Initiated payment flow runs"
          icon={<Activity className="h-5 w-5 text-indigo-500" />}
        />
        <StatCard 
          title="Rate Limit Blockages" 
          value={rateLimitHits} 
          description="Total block HTTP 429 hits"
          icon={<ShieldAlert className="h-5 w-5 text-rose-500" />}
        />
        <StatCard 
          title="Settled Batches" 
          value={settlementSuccess} 
          description="Settled double-entry postings"
          icon={<Layers className="h-5 w-5 text-emerald-500" />}
        />
        <StatCard 
          title="RabbitMQ Queue Depth" 
          value={queueDepth} 
          description="Pending message settlement ACKs"
          icon={<Cpu className="h-5 w-5 text-amber-500" />}
        />
      </div>

      {/* Charts section: real-time telemetry */}
      <div className="bg-card border border-card-border p-6 rounded-lg shadow-sm flex flex-col">
        <div className="flex justify-between items-center mb-6">
          <h3 className="text-base font-bold text-foreground">Real-Time Metrics Telemetry (5s poll window)</h3>
          <span className="inline-flex items-center gap-1 text-xs font-bold text-emerald-600 animate-pulse">
            <span className="h-2 w-2 rounded-full bg-emerald-500" />
            Live Polling
          </span>
        </div>

        <div className="h-96 w-full flex-1">
          <ResponsiveContainer width="100%" height="100%">
            <LineChart data={history} margin={{ top: 10, right: 10, left: -20, bottom: 0 }}>
              <CartesianGrid strokeDasharray="3 3" stroke={gridColor} />
              <XAxis dataKey="time" stroke={labelColor} fontSize={11} tickLine={false} />
              <YAxis stroke={labelColor} fontSize={11} tickLine={false} />
              <Tooltip
                contentStyle={{
                  backgroundColor: isDark ? '#111827' : '#ffffff',
                  borderColor: isDark ? '#1f2937' : '#e2e8f0',
                  color: isDark ? '#f8fafc' : '#0f172a',
                  borderRadius: '8px'
                }}
              />
              <Line type="monotone" dataKey="throughput" stroke="#6366f1" strokeWidth={2} name="Total Payments" activeDot={{ r: 6 }} />
              <Line type="monotone" dataKey="queueDepth" stroke="#f59e0b" strokeWidth={2} name="Queue Depth" />
              <Line type="monotone" dataKey="rateLimitHits" stroke="#ef4444" strokeWidth={2} name="Rate Limits" />
            </LineChart>
          </ResponsiveContainer>
        </div>
      </div>
    </div>
  );
};
