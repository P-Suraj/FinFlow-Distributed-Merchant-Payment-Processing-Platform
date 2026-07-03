import React, { useState } from 'react';
import { SectionHeader } from '../components/Shared';
import { useToast } from '../components/Toast';
import { Copy, Terminal, ExternalLink, Code2, Play } from 'lucide-react';

export const Developer: React.FC = () => {
  const toast = useToast();
  const [activeTab, setActiveTab] = useState<'payments' | 'wallets'>('payments');

  const handleCopy = (text: string) => {
    navigator.clipboard.writeText(text);
    toast.success('Snippet copied to clipboard');
  };

  const curlSnippets = {
    payments: {
      title: 'Initiate a Payment',
      description: 'Trigger a mock customer pre-funded wallet debit transaction. Injects Idempotency-Key.',
      curl: `curl -X POST http://localhost:8080/api/v1/payments \\
  -H "Content-Type: application/json" \\
  -H "X-API-KEY: YOUR_API_SECRET_KEY" \\
  -H "Idempotency-Key: ${Math.random().toString(36).substring(2, 15)}" \\
  -d '{
    "amount": 35.50,
    "currency": "INR",
    "paymentMethod": "WALLET",
    "customerRef": "student_007@college.edu"
  }'`
    },
    wallets: {
      title: 'Top-up Customer Wallet',
      description: 'Pre-fund a customer wallet balance via external gateway settlement suspense.',
      curl: `curl -X POST http://localhost:8080/api/v1/wallets/topup \\
  -H "Content-Type: application/json" \\
  -H "X-API-KEY: YOUR_API_SECRET_KEY" \\
  -d '{
    "customerRef": "student_007@college.edu",
    "amount": 100.00,
    "currency": "INR"
  }'`
    }
  };

  return (
    <div className="space-y-8 animate-fade-in">
      <SectionHeader
        title="Developer Console & Sandbox"
        description="Integrate with the FinFlow REST API. Inspect copyable snippets and interactive tools."
      />

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-8">
        {/* Left column: tabs selection and cURL console */}
        <div className="lg:col-span-2 space-y-6">
          <div className="bg-card border border-card-border rounded-lg shadow-sm overflow-hidden">
            {/* Header Tabs */}
            <div className="flex border-b border-card-border bg-slate-500/5">
              <button
                onClick={() => setActiveTab('payments')}
                className={`px-6 py-3 font-bold text-xs uppercase tracking-wider border-r border-card-border flex items-center gap-1.5 transition-colors ${
                  activeTab === 'payments' ? 'bg-card text-primary' : 'text-muted hover:text-foreground'
                }`}
              >
                <Code2 className="h-4 w-4" />
                Payments API
              </button>
              <button
                onClick={() => setActiveTab('wallets')}
                className={`px-6 py-3 font-bold text-xs uppercase tracking-wider flex items-center gap-1.5 transition-colors ${
                  activeTab === 'wallets' ? 'bg-card text-primary' : 'text-muted hover:text-foreground'
                }`}
              >
                <Code2 className="h-4 w-4" />
                Wallets API
              </button>
            </div>

            {/* Console body */}
            <div className="p-6 space-y-4">
              <div>
                <h3 className="text-sm font-bold text-foreground">{curlSnippets[activeTab].title}</h3>
                <p className="text-xs text-muted mt-1">{curlSnippets[activeTab].description}</p>
              </div>

              {/* cURL Console Terminal display */}
              <div className="relative">
                <pre className="p-4 bg-slate-900 border border-slate-800 rounded-xl font-mono text-xs text-indigo-300 overflow-x-auto select-all block leading-relaxed pr-12">
                  {curlSnippets[activeTab].curl}
                </pre>
                <button
                  onClick={() => handleCopy(curlSnippets[activeTab].curl)}
                  className="absolute top-3 right-3 p-1.5 rounded bg-slate-800 hover:bg-slate-700 text-slate-300 hover:text-white transition-colors"
                  title="Copy cURL command"
                >
                  <Copy className="h-4 w-4" />
                </button>
              </div>
            </div>
          </div>
        </div>

        {/* Right column: swagger references */}
        <div className="bg-card border border-card-border p-6 rounded-lg shadow-sm h-fit space-y-6">
          <h3 className="text-sm font-bold text-foreground flex items-center gap-2">
            <Terminal className="h-4 w-4 text-primary" />
            API References
          </h3>

          <div className="space-y-4 text-xs font-semibold">
            {/* Swagger endpoint link */}
            <a
              href="http://localhost:8080/swagger-ui.html"
              target="_blank"
              rel="noreferrer"
              className="flex items-center justify-between p-4 border border-card-border rounded-lg bg-secondary/30 hover:bg-secondary transition-colors cursor-pointer text-foreground group"
            >
              <div className="space-y-0.5">
                <p className="font-bold">Interactive Swagger UI</p>
                <p className="text-muted text-[10px] font-medium">Explore and trigger backend routes directly</p>
              </div>
              <ExternalLink className="h-4 w-4 text-muted group-hover:text-primary transition-colors" />
            </a>

            {/* OpenAPI endpoint link */}
            <a
              href="http://localhost:8080/v3/api-docs"
              target="_blank"
              rel="noreferrer"
              className="flex items-center justify-between p-4 border border-card-border rounded-lg bg-secondary/30 hover:bg-secondary transition-colors cursor-pointer text-foreground group"
            >
              <div className="space-y-0.5">
                <p className="font-bold">OpenAPI Specifications</p>
                <p className="text-muted text-[10px] font-medium">Download JSON format schemas specification</p>
              </div>
              <ExternalLink className="h-4 w-4 text-muted group-hover:text-primary transition-colors" />
            </a>
          </div>
        </div>
      </div>
    </div>
  );
};
