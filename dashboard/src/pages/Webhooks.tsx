import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { webhooksApi } from '../api/webhooks';
import { SectionHeader, StatusBadge } from '../components/Shared';
import { formatDateTime } from '../lib/formatters';
import { useToast } from '../components/Toast';
import { Webhook, Plus, CheckCircle, HelpCircle, Eye, EyeOff, ShieldAlert, Sparkles, Copy } from 'lucide-react';
import { WebhookEndpoint } from '../types';

export const Webhooks: React.FC = () => {
  const toast = useToast();
  const queryClient = useQueryClient();

  // Create Endpoint states
  const [urlInput, setUrlInput] = useState('');
  const [secretInput, setSecretInput] = useState('');
  const [isRegistering, setIsRegistering] = useState(false);
  const [showSecret, setShowSecret] = useState<Record<string, boolean>>({});

  // 1. Query registered webhooks
  const {
    data: endpoints,
    isLoading: isEndpointsLoading,
    error: endpointsError,
    refetch: refetchEndpoints
  } = useQuery({
    queryKey: ['webhooksList'],
    queryFn: webhooksApi.getEndpoints
  });

  const toggleSecret = (id: string) => {
    setShowSecret(prev => ({ ...prev, [id]: !prev[id] }));
  };

  const handleCopySecret = (secret: string) => {
    navigator.clipboard.writeText(secret);
    toast.success('Signing secret copied to clipboard');
  };

  // 2. Submit new webhook endpoint registration
  const handleRegisterSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!urlInput.trim()) {
      toast.error('URL endpoint callback is required');
      return;
    }

    setIsRegistering(true);
    try {
      await webhooksApi.createEndpoint({
        url: urlInput.trim(),
        secret: secretInput.trim() || undefined as any // Server will generate if empty
      });
      
      toast.success('Webhook endpoint registered successfully!');
      setUrlInput('');
      setSecretInput('');
      queryClient.invalidateQueries({ queryKey: ['webhooksList'] });
    } catch (err: any) {
      toast.error(err.response?.data?.detail || 'Failed to register webhook endpoint');
    } finally {
      setIsRegistering(false);
    }
  };

  return (
    <div className="space-y-8 animate-fade-in">
      <SectionHeader
        title="Signed Webhooks"
        description="Configure target webhook endpoints to receive secure, real-time transaction event callbacks."
      />

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-8">
        {/* Left column: Endpoints table */}
        <div className="lg:col-span-2 space-y-6">
          <div className="bg-card border border-card-border rounded-lg shadow-sm overflow-hidden">
            <div className="px-6 py-4 border-b border-card-border bg-slate-500/5">
              <h3 className="text-sm font-bold text-foreground flex items-center gap-2">
                <Webhook className="h-4 w-4 text-primary" />
                Active Endpoints
              </h3>
            </div>
            
            {isEndpointsLoading ? (
              <div className="p-8 space-y-4">
                <div className="h-10 bg-muted/10 rounded animate-pulse" />
                <div className="h-10 bg-muted/10 rounded animate-pulse" />
              </div>
            ) : endpointsError ? (
              <div className="p-8 text-center text-muted font-medium">
                Failed to load webhooks. Make sure the database schema is initialized.
              </div>
            ) : endpoints && endpoints.length > 0 ? (
              <div className="divide-y divide-card-border">
                {endpoints.map((ep: WebhookEndpoint) => (
                  <div key={ep.id} className="p-6 flex flex-col sm:flex-row sm:items-center justify-between gap-4 hover:bg-slate-500/5 transition-colors">
                    <div className="space-y-1 flex-1 min-w-0">
                      <p className="font-bold text-sm text-foreground truncate">{ep.url}</p>
                      
                      {/* Signing Secret */}
                      <div className="flex items-center gap-2 text-xs font-semibold text-muted">
                        <span>Signing Secret:</span>
                        <span className="font-mono text-slate-500 bg-secondary px-1.5 py-0.5 rounded">
                          {showSecret[ep.id] ? ep.secret : '••••••••••••••••••••'}
                        </span>
                        <button 
                          onClick={() => toggleSecret(ep.id)} 
                          className="hover:text-foreground text-[10px] font-bold underline"
                        >
                          {showSecret[ep.id] ? 'Hide' : 'Reveal'}
                        </button>
                        <button 
                          onClick={() => handleCopySecret(ep.secret)} 
                          className="hover:text-foreground text-[10px] font-bold flex items-center gap-0.5"
                        >
                          <Copy className="h-3 w-3" />
                        </button>
                      </div>

                      <p className="text-[10px] text-slate-400">Created: {formatDateTime(ep.createdAt)}</p>
                    </div>

                    <div className="flex items-center gap-3">
                      <StatusBadge status={ep.active ? 'ACTIVE' : 'INACTIVE'} />
                    </div>
                  </div>
                ))}
              </div>
            ) : (
              <div className="p-12 text-center text-muted font-medium text-sm">
                No webhook callback endpoints configured yet.
              </div>
            )}
          </div>

          {/* Verification guide card */}
          <div className="bg-card border border-card-border p-6 rounded-lg shadow-sm space-y-4">
            <h4 className="text-sm font-bold text-foreground flex items-center gap-2">
              <ShieldAlert className="h-4 w-4 text-indigo-500" />
              Cryptographic Signature Verification Guide
            </h4>
            <div className="text-xs text-muted leading-relaxed space-y-2 font-medium">
              <p>
                FinFlow secures outbound webhooks by appending a cryptographic header: 
                <strong className="text-foreground font-mono bg-secondary px-1 py-0.5 rounded ml-1">X-FinFlow-Signature</strong>
              </p>
              <p>
                To prevent replay attacks, FinFlow also issues a timestamp header:
                <strong className="text-foreground font-mono bg-secondary px-1 py-0.5 rounded ml-1">X-FinFlow-Timestamp</strong>
              </p>
              <p>
                Verification logic computes an HMAC-SHA256 hash over the payload using the endpoint signing secret:
              </p>
              <pre className="p-3 bg-slate-900 border border-slate-800 rounded-xl font-mono text-[10px] text-indigo-300 block select-all">
{`String signaturePayload = timestamp + "." + webhookPayload;
String expectedSignature = HmacSha256(signaturePayload, signingSecret);`}
              </pre>
            </div>
          </div>
        </div>

        {/* Right column: Register Form card */}
        <div className="bg-card border border-card-border p-6 rounded-lg shadow-sm h-fit">
          <h3 className="text-sm font-bold text-foreground flex items-center gap-2 mb-6">
            <Plus className="h-4 w-4 text-primary" />
            Register Webhook Callback
          </h3>

          <form onSubmit={handleRegisterSubmit} className="space-y-4">
            <div>
              <label className="block text-xs font-bold text-muted uppercase tracking-wider mb-2">
                Callback Destination URL
              </label>
              <input
                type="url"
                required
                value={urlInput}
                onChange={(e) => setUrlInput(e.target.value)}
                placeholder="https://api.autoprint.com/callbacks"
                className="w-full px-4 py-2 bg-secondary/30 border border-card-border rounded-lg focus:outline-none focus:ring-1 focus:ring-primary focus:border-primary text-sm text-foreground placeholder-muted font-mono"
              />
            </div>

            <div>
              <label className="block text-xs font-bold text-muted uppercase tracking-wider mb-2">
                Custom Signing Secret (Optional)
              </label>
              <input
                type="text"
                value={secretInput}
                onChange={(e) => setSecretInput(e.target.value)}
                placeholder="Auto-generated if left empty"
                className="w-full px-4 py-2 bg-secondary/30 border border-card-border rounded-lg focus:outline-none focus:ring-1 focus:ring-primary focus:border-primary text-sm text-foreground placeholder-muted font-mono"
              />
            </div>

            <button
              type="submit"
              disabled={isRegistering}
              className="w-full flex items-center justify-center gap-2 mt-4 py-2 px-4 bg-primary hover:bg-primary/90 text-primary-foreground text-sm font-semibold rounded-lg shadow-sm disabled:opacity-50 transition-all"
            >
              {isRegistering ? (
                <span className="inline-block h-4 w-4 border-2 border-white border-t-transparent rounded-full animate-spin" />
              ) : (
                'Add Endpoint'
              )}
            </button>
          </form>
        </div>
      </div>
    </div>
  );
};
