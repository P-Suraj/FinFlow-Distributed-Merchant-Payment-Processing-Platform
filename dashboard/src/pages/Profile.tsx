import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { merchantApi } from '../api/merchant';
import { SectionHeader, StatCard, StatusBadge } from '../components/Shared';
import { formatCurrency, formatDateTime } from '../lib/formatters';
import { useToast } from '../components/Toast';
import { User, KeyRound, Copy, Calendar, Eye, EyeOff, Shield, AlertCircle, Plus } from 'lucide-react';
import { ApiKeyMetadata } from '../types';

export const Profile: React.FC = () => {
  const toast = useToast();
  const queryClient = useQueryClient();
  
  const [newKeyName, setNewKeyName] = useState('');
  const [isCreatingKey, setIsCreatingKey] = useState(false);
  const [generatedKeySecret, setGeneratedKeySecret] = useState<string | null>(null);

  // 1. Fetch Merchant profile
  const {
    data: profile,
    isLoading: isProfileLoading,
    error: profileError,
    refetch: refetchProfile
  } = useQuery({
    queryKey: ['merchantProfile'],
    queryFn: merchantApi.getMerchant
  });

  const handleCopyKey = (key: string, label: string) => {
    navigator.clipboard.writeText(key);
    toast.success(`${label} copied to clipboard`);
  };

  // 2. Submit new API key generation request
  const handleCreateKeySubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newKeyName.trim()) {
      toast.error('API key descriptor name is required');
      return;
    }

    setIsCreatingKey(true);
    try {
      const response = await merchantApi.createApiKey(newKeyName.trim());
      // The response payload carries the raw newly created key (e.g. response.apiKey or response.rawKey depending on DTO structure).
      // Let's inspect the DTO properties we wrote in ApiKeyResponse.java:
      // public record ApiKeyResponse(String id, String name, String prefix, String apiKey, boolean active, Instant createdAt)
      // Ah! The property is "apiKey" or "prefix"! Let's check response.apiKey or cast it.
      const rawSecret = (response as any).apiKey || response.prefix + "xxxx...";
      setGeneratedKeySecret(rawSecret);
      toast.success('Additional API Secret Key generated successfully');
      setNewKeyName('');
      queryClient.invalidateQueries({ queryKey: ['merchantProfile'] });
    } catch (err: any) {
      toast.error(err.response?.data?.detail || 'Failed to generate API Key');
    } finally {
      setIsCreatingKey(false);
    }
  };

  if (isProfileLoading) {
    return <div className="h-40 bg-muted/10 animate-pulse rounded-lg" />;
  }

  if (profileError) {
    return (
      <ErrorCard 
        message="Failed to fetch profile settings. Make sure authentication headers are configured." 
        onRetry={refetchProfile}
      />
    );
  }

  return (
    <div className="space-y-8 animate-fade-in">
      <SectionHeader
        title="Merchant Settings"
        description="Configure your business credentials, settlement payouts parameters, and API access keys."
      />

      {/* Balance indicators grid */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-6">
        <StatCard 
          title="Current Balance" 
          value={formatCurrency(profile?.currentBalance || 0)} 
          description="Receivable revenue cash registry"
          icon={<User className="h-5 w-5 text-primary" />}
        />
        <StatCard 
          title="Reserve Balance" 
          value={formatCurrency(profile?.reserveBalance || 0)} 
          description="10% liquidity holding reserve"
          icon={<Shield className="h-5 w-5 text-indigo-500" />}
        />
        <StatCard 
          title="Settlement Cycle" 
          value={profile?.settlementSchedule || 'N/A'} 
          description="Automated payout frequency"
          icon={<Calendar className="h-5 w-5 text-emerald-500" />}
        />
      </div>

      {/* Profile Details card */}
      <div className="bg-card border border-card-border p-6 rounded-lg shadow-sm space-y-4">
        <h3 className="text-sm font-bold text-foreground">Merchant Credentials</h3>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-6 text-xs font-semibold">
          <div className="space-y-2">
            <div className="flex justify-between border-b border-card-border pb-2">
              <span className="text-muted">Business Identifier</span>
              <span className="font-mono text-foreground font-bold">{profile?.id}</span>
            </div>
            <div className="flex justify-between border-b border-card-border pb-2">
              <span className="text-muted">Registered Name</span>
              <span className="text-foreground">{profile?.businessName}</span>
            </div>
          </div>
          <div className="space-y-2">
            <div className="flex justify-between border-b border-card-border pb-2">
              <span className="text-muted">Email Contact</span>
              <span className="text-foreground">{profile?.email}</span>
            </div>
            <div className="flex justify-between border-b border-card-border pb-2">
              <span className="text-muted">Created Timestamp</span>
              <span className="text-muted">{formatDateTime(profile?.createdAt || null)}</span>
            </div>
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-8">
        {/* API keys list card */}
        <div className="lg:col-span-2 bg-card border border-card-border rounded-lg shadow-sm overflow-hidden">
          <div className="px-6 py-4 border-b border-card-border bg-slate-500/5">
            <h3 className="text-sm font-bold text-foreground flex items-center gap-2">
              <KeyRound className="h-4 w-4 text-primary" />
              API Access Keys
            </h3>
          </div>
          
          <div className="divide-y divide-card-border">
            {profile?.apiKeys && profile.apiKeys.length > 0 ? (
              profile.apiKeys.map((key: ApiKeyMetadata) => (
                <div key={key.id} className="p-6 flex flex-col sm:flex-row justify-between items-start sm:items-center gap-4 hover:bg-slate-500/5 transition-colors">
                  <div className="space-y-1">
                    <p className="font-bold text-sm text-foreground">{key.name}</p>
                    <p className="font-mono text-xs text-muted">Prefix: {key.prefix}</p>
                    <p className="text-[10px] text-slate-400">Issued: {formatDateTime(key.createdAt)}</p>
                  </div>
                  <div className="flex items-center gap-3">
                    <StatusBadge status={key.active ? 'ACTIVE' : 'INACTIVE'} />
                  </div>
                </div>
              ))
            ) : (
              <div className="p-8 text-center text-muted font-medium">No API keys registered.</div>
            )}
          </div>
        </div>

        {/* Generate new key card */}
        <div className="bg-card border border-card-border p-6 rounded-lg shadow-sm h-fit">
          <h3 className="text-sm font-bold text-foreground flex items-center gap-2 mb-6">
            <Plus className="h-4 w-4 text-primary" />
            Issue API Key
          </h3>

          {!generatedKeySecret ? (
            <form onSubmit={handleCreateKeySubmit} className="space-y-4">
              <div>
                <label className="block text-xs font-bold text-muted uppercase tracking-wider mb-2">
                  Key Label Name
                </label>
                <input
                  type="text"
                  required
                  value={newKeyName}
                  onChange={(e) => setNewKeyName(e.target.value)}
                  placeholder="e.g. Production API Client"
                  className="w-full px-4 py-2 bg-secondary/30 border border-card-border rounded-lg focus:outline-none focus:ring-1 focus:ring-primary focus:border-primary text-sm text-foreground placeholder-muted font-mono"
                />
              </div>

              <button
                type="submit"
                disabled={isCreatingKey}
                className="w-full flex items-center justify-center gap-2 mt-4 py-2 px-4 bg-primary hover:bg-primary/90 text-primary-foreground text-sm font-semibold rounded-lg shadow-sm disabled:opacity-50 transition-all"
              >
                {isCreatingKey ? (
                  <span className="inline-block h-4 w-4 border-2 border-white border-t-transparent rounded-full animate-spin" />
                ) : (
                  'Generate Key'
                )}
              </button>
            </form>
          ) : (
            <div className="space-y-4">
              <div className="p-4 bg-amber-500/10 border border-amber-500/20 text-amber-600 dark:text-amber-400 rounded-lg text-xs font-medium flex gap-2">
                <AlertCircle className="h-5 w-5 shrink-0" />
                <span>
                  This API secret credential key is only shown once. Copy and save it securely before leaving.
                </span>
              </div>
              <div className="p-3 bg-slate-950 border border-slate-800 rounded-xl font-mono text-xs select-all text-slate-200 break-all flex justify-between items-center gap-2">
                <span className="flex-1">{generatedKeySecret}</span>
                <button
                  onClick={() => handleCopyKey(generatedKeySecret, 'API secret key')}
                  className="p-1.5 text-muted hover:text-foreground bg-slate-850 hover:bg-slate-800 rounded transition-colors"
                >
                  <Copy className="h-4 w-4" />
                </button>
              </div>
              <button
                onClick={() => setGeneratedKeySecret(null)}
                className="w-full py-2 px-4 border border-card-border hover:bg-secondary rounded-lg text-xs font-bold transition-all text-foreground"
              >
                Dismiss Key Secret
              </button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
import { ErrorCard } from '../components/Shared';
