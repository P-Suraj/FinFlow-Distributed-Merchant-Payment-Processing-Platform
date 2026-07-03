import React, { lazy, Suspense } from 'react';
import { BrowserRouter as Router, Routes, Route, Navigate } from 'react-router-dom';
import { QueryClientProvider } from '@tanstack/react-query';
import { queryClient } from './lib/queryClient';
import { ThemeProvider } from './contexts/ThemeContext';
import { ToastProvider } from './components/Toast';
import { AuthProvider } from './auth/AuthProvider';
import { useAuth } from './auth/useAuth';
import { SidebarLayout } from './layouts/SidebarLayout';

// Lazy load console page components for bundle size optimizations
const Login = lazy(() => import('./pages/Login').then(m => ({ default: m.Login })));
const Overview = lazy(() => import('./pages/Overview').then(m => ({ default: m.Overview })));
const Payments = lazy(() => import('./pages/Payments').then(m => ({ default: m.Payments })));
const Ledger = lazy(() => import('./pages/Ledger').then(m => ({ default: m.Ledger })));
const Wallets = lazy(() => import('./pages/Wallets').then(m => ({ default: m.Wallets })));
const Webhooks = lazy(() => import('./pages/Webhooks').then(m => ({ default: m.Webhooks })));
const Metrics = lazy(() => import('./pages/Metrics').then(m => ({ default: m.Metrics })));
const Developer = lazy(() => import('./pages/Developer').then(m => ({ default: m.Developer })));
const Profile = lazy(() => import('./pages/Profile').then(m => ({ default: m.Profile })));

// Loading placeholder fallback inside Suspense boundaries
const SuspenseLoader: React.FC = () => (
  <div className="h-96 w-full flex flex-col justify-center items-center gap-3">
    <span className="inline-block h-8 w-8 border-4 border-indigo-500 border-t-transparent rounded-full animate-spin" />
    <span className="text-xs text-muted font-bold tracking-wider animate-pulse">Loading View...</span>
  </div>
);

// Route protection guard component
const ProtectedRoute: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { isAuthenticated, isLoading } = useAuth();

  if (isLoading) {
    return (
      <div className="min-h-screen bg-slate-950 flex flex-col justify-center items-center gap-4 text-slate-100">
        <span className="inline-block h-8 w-8 border-4 border-indigo-500 border-t-transparent rounded-full animate-spin" />
        <span className="text-sm font-semibold tracking-wider animate-pulse">Initializing Session...</span>
      </div>
    );
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }

  return <SidebarLayout>{children}</SidebarLayout>;
};

function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider>
            <Router>
              <Suspense fallback={<SuspenseLoader />}>
                <Routes>
                  {/* Public console access routes */}
                  <Route path="/login" element={<Login />} />

                  {/* Secured dashboard routes */}
                  <Route
                    path="/"
                    element={
                      <ProtectedRoute>
                        <Overview />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/payments"
                    element={
                      <ProtectedRoute>
                        <Payments />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/ledger"
                    element={
                      <ProtectedRoute>
                        <Ledger />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/wallets"
                    element={
                      <ProtectedRoute>
                        <Wallets />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/webhooks"
                    element={
                      <ProtectedRoute>
                        <Webhooks />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/metrics"
                    element={
                      <ProtectedRoute>
                        <Metrics />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/developer"
                    element={
                      <ProtectedRoute>
                        <Developer />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/profile"
                    element={
                      <ProtectedRoute>
                        <Profile />
                      </ProtectedRoute>
                    }
                  />

                  {/* Default fallback route */}
                  <Route path="*" element={<Navigate to="/" replace />} />
                </Routes>
              </Suspense>
            </Router>
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>
    </QueryClientProvider>
  );
}

export default App;
