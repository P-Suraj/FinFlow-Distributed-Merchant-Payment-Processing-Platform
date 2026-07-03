import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/useAuth';
import { useToast } from '../components/Toast';
import apiClient from '../lib/axios';
import { KeyRound, Sparkles, UserPlus, ArrowRight, Eye, EyeOff } from 'lucide-react';

export const Login: React.FC = () => {
  const { login, isAuthenticated } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();

  React.useEffect(() => {
    if (isAuthenticated) {
      navigate('/');
    }
  }, [isAuthenticated, navigate]);

  const [apiKeyInput, setApiKeyInput] = useState('');
  const [isLoggingIn, setIsLoggingIn] = useState(false);
  const [showKey, setShowKey] = useState(false);

  // Merchant Onboarding Registration State
  const [isRegisterMode, setIsRegisterMode] = useState(false);
  const [regName, setRegName] = useState('');
  const [regEmail, setRegEmail] = useState('');
  const [isRegistering, setIsRegistering] = useState(false);
  const [newKeyIssued, setNewKeyIssued] = useState<string | null>(null);

  const handleLoginSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!apiKeyInput.trim()) {
      toast.error('API key is required');
      return;
    }

    setIsLoggingIn(true);
    try {
      await login(apiKeyInput.trim());
      toast.success('Authentication successful');
      navigate('/');
    } catch (err: any) {
      toast.error(err.response?.data?.title || 'Invalid API Key');
    } finally {
      setIsLoggingIn(false);
    }
  };

  const handleRegisterSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!regName.trim() || !regEmail.trim()) {
      toast.error('Business name and Email are required');
      return;
    }

    setIsRegistering(true);
    try {
      const response = await apiClient.post('/v1/merchants', {
        name: regName.trim(),
        email: regEmail.trim(),
      });
      setNewKeyIssued(response.data.apiKey);
      setApiKeyInput(response.data.apiKey);
      toast.success('Merchant profile created successfully!');
    } catch (err: any) {
      toast.error(err.response?.data?.detail || 'Onboarding registration failed');
    } finally {
      setIsRegistering(false);
    }
  };

  const handleCopyNewKey = () => {
    if (newKeyIssued) {
      navigator.clipboard.writeText(newKeyIssued);
      toast.success('API Key copied to clipboard');
    }
  };

  return (
    <div className="min-h-screen bg-slate-950 flex flex-col justify-center py-12 sm:px-6 lg:px-8 text-slate-100 font-sans select-none relative overflow-hidden">
      {/* Background Gradients for Premium Tech feel */}
      <div className="absolute top-0 left-0 right-0 h-96 bg-gradient-to-b from-indigo-900/20 via-transparent to-transparent pointer-events-none" />
      <div className="absolute -top-40 -right-40 w-96 h-96 bg-indigo-500/10 rounded-full filter blur-3xl pointer-events-none" />
      
      <div className="sm:mx-auto sm:w-full sm:max-w-md text-center z-10">
        <div className="inline-flex items-center justify-center p-3 rounded-2xl bg-indigo-500/15 text-indigo-400 mb-4 border border-indigo-500/20 shadow-inner">
          <Sparkles className="h-8 w-8" />
        </div>
        <h2 className="text-3xl font-extrabold tracking-tight">FinFlow Merchant Console</h2>
        <p className="text-sm text-slate-400 mt-2 font-medium">
          {isRegisterMode ? 'Register a new merchant account' : 'Access your merchant transactions & ledger'}
        </p>
      </div>

      <div className="mt-8 sm:mx-auto sm:w-full sm:max-w-md z-10">
        <div className="bg-slate-900 border border-slate-800 py-8 px-6 shadow-2xl rounded-2xl sm:px-10">
          {!newKeyIssued ? (
            !isRegisterMode ? (
              // Login Form
              <form onSubmit={handleLoginSubmit} className="space-y-6">
                <div>
                  <label htmlFor="api-key" className="block text-xs font-bold text-slate-300 uppercase tracking-wider">
                    API Secret Key
                  </label>
                  <div className="mt-2 relative rounded-md shadow-sm">
                    <div className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none text-slate-500">
                      <KeyRound className="h-4 w-4" />
                    </div>
                    <input
                      id="api-key"
                      type={showKey ? 'text' : 'password'}
                      required
                      value={apiKeyInput}
                      onChange={(e) => setApiKeyInput(e.target.value)}
                      placeholder="ff_live_..."
                      className="block w-full pl-10 pr-10 py-3 bg-slate-950 border border-slate-800 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-500/50 focus:border-indigo-500 text-sm font-mono text-slate-100 placeholder-slate-600 transition-all"
                    />
                    <button
                      type="button"
                      onClick={() => setShowKey(!showKey)}
                      className="absolute inset-y-0 right-0 pr-3 flex items-center text-slate-500 hover:text-slate-300"
                    >
                      {showKey ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                    </button>
                  </div>
                </div>

                <button
                  type="submit"
                  disabled={isLoggingIn}
                  className="w-full flex justify-center items-center gap-2 py-3 px-4 border border-transparent rounded-xl text-sm font-bold text-white bg-indigo-600 hover:bg-indigo-500 focus:outline-none focus:ring-2 focus:ring-offset-2 focus:ring-indigo-500 disabled:opacity-50 transition-all shadow-lg shadow-indigo-600/20"
                >
                  {isLoggingIn ? (
                    <span className="inline-block h-4 w-4 border-2 border-white border-t-transparent rounded-full animate-spin" />
                  ) : (
                    <>
                      Connect Console
                      <ArrowRight className="h-4 w-4" />
                    </>
                  )}
                </button>

                <div className="text-center pt-2">
                  <button
                    type="button"
                    onClick={() => setIsRegisterMode(true)}
                    className="inline-flex items-center gap-1.5 text-xs font-bold text-indigo-400 hover:text-indigo-300 transition-colors"
                  >
                    <UserPlus className="h-3.5 w-3.5" />
                    Register a new merchant profile
                  </button>
                </div>
              </form>
            ) : (
              // Onboarding Registration Form
              <form onSubmit={handleRegisterSubmit} className="space-y-6">
                <div>
                  <label htmlFor="business-name" className="block text-xs font-bold text-slate-300 uppercase tracking-wider">
                    Business Name
                  </label>
                  <div className="mt-2">
                    <input
                      id="business-name"
                      type="text"
                      required
                      value={regName}
                      onChange={(e) => setRegName(e.target.value)}
                      placeholder="e.g. AutoPrint"
                      className="block w-full px-4 py-3 bg-slate-950 border border-slate-800 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-500/50 focus:border-indigo-500 text-sm text-slate-100 placeholder-slate-600 transition-all"
                    />
                  </div>
                </div>

                <div>
                  <label htmlFor="business-email" className="block text-xs font-bold text-slate-300 uppercase tracking-wider">
                    Contact Email Address
                  </label>
                  <div className="mt-2">
                    <input
                      id="business-email"
                      type="email"
                      required
                      value={regEmail}
                      onChange={(e) => setRegEmail(e.target.value)}
                      placeholder="billing@autoprint.com"
                      className="block w-full px-4 py-3 bg-slate-950 border border-slate-800 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-500/50 focus:border-indigo-500 text-sm text-slate-100 placeholder-slate-600 transition-all"
                    />
                  </div>
                </div>

                <button
                  type="submit"
                  disabled={isRegistering}
                  className="w-full flex justify-center items-center gap-2 py-3 px-4 border border-transparent rounded-xl text-sm font-bold text-white bg-indigo-600 hover:bg-indigo-500 focus:outline-none focus:ring-2 focus:ring-offset-2 focus:ring-indigo-500 disabled:opacity-50 transition-all shadow-lg shadow-indigo-600/20"
                >
                  {isRegistering ? (
                    <span className="inline-block h-4 w-4 border-2 border-white border-t-transparent rounded-full animate-spin" />
                  ) : (
                    <>
                      Submit Onboarding
                      <ArrowRight className="h-4 w-4" />
                    </>
                  )}
                </button>

                <div className="text-center pt-2">
                  <button
                    type="button"
                    onClick={() => setIsRegisterMode(false)}
                    className="text-xs font-bold text-indigo-400 hover:text-indigo-300 transition-colors"
                  >
                    Return to console login
                  </button>
                </div>
              </form>
            )
          ) : (
            // Onboarding Success Key Delivery screen
            <div className="space-y-6">
              <div className="p-4 bg-emerald-950/30 border border-emerald-500/20 text-emerald-300 rounded-xl text-xs text-center font-medium">
                Merchant account created! Below is your credential secret key. Make sure to copy and save it securely.
              </div>

              <div>
                <label className="block text-xs font-bold text-slate-300 uppercase tracking-wider">
                  Raw API Key (Issued Once)
                </label>
                <div className="mt-2 p-3 bg-slate-950 border border-slate-800 rounded-xl font-mono text-xs break-all select-all flex justify-between items-center text-slate-200">
                  <span className="flex-1">{newKeyIssued}</span>
                </div>
              </div>

              <div className="flex gap-3">
                <button
                  onClick={handleCopyNewKey}
                  className="flex-1 py-3 px-4 rounded-xl text-xs font-bold bg-slate-800 hover:bg-slate-700 transition-all"
                >
                  Copy Key
                </button>
                <button
                  onClick={() => {
                    setNewKeyIssued(null);
                    setIsRegisterMode(false);
                  }}
                  className="flex-1 py-3 px-4 rounded-xl text-xs font-bold bg-indigo-600 hover:bg-indigo-500 text-white transition-all shadow-lg shadow-indigo-600/20"
                >
                  Proceed to Login
                </button>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
