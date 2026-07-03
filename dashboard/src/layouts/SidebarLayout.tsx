import React, { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/useAuth';
import { useTheme } from '../contexts/ThemeContext';
import { 
  LayoutDashboard, 
  CreditCard, 
  BookOpen, 
  Wallet, 
  Webhook, 
  BarChart3, 
  Code2, 
  User, 
  LogOut, 
  Sun, 
  Moon, 
  Laptop,
  Menu,
  X,
  Sparkles
} from 'lucide-react';

interface SidebarLayoutProps {
  children: React.ReactNode;
}

export const SidebarLayout: React.FC<SidebarLayoutProps> = ({ children }) => {
  const { logout, merchantName, merchantEmail } = useAuth();
  const { theme, setTheme, isDark } = useTheme();
  const location = useLocation();
  const navigate = useNavigate();
  const [isMobileMenuOpen, setIsMobileMenuOpen] = useState(false);

  const navigation = [
    { name: 'Overview', href: '/', icon: LayoutDashboard },
    { name: 'Payments', href: '/payments', icon: CreditCard },
    { name: 'Ledger', href: '/ledger', icon: BookOpen },
    { name: 'Wallets', href: '/wallets', icon: Wallet },
    { name: 'Webhooks', href: '/webhooks', icon: Webhook },
    { name: 'Metrics', href: '/metrics', icon: BarChart3 },
    { name: 'API Explorer', href: '/developer', icon: Code2 },
    { name: 'Profile', href: '/profile', icon: User },
  ];

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  return (
    <div className="min-h-screen bg-background text-foreground flex flex-col md:flex-row">
      {/* Header for Mobile Screen */}
      <header className="md:hidden flex items-center justify-between p-4 bg-card border-b border-card-border sticky top-0 z-40">
        <div className="flex items-center gap-2">
          <div className="bg-primary text-primary-foreground p-1.5 rounded-lg">
            <Sparkles className="h-5 w-5" />
          </div>
          <span className="font-bold tracking-tight text-lg">FinFlow</span>
        </div>
        <button 
          onClick={() => setIsMobileMenuOpen(!isMobileMenuOpen)}
          className="p-1 rounded-md hover:bg-secondary text-muted"
        >
          {isMobileMenuOpen ? <X className="h-6 w-6" /> : <Menu className="h-6 w-6" />}
        </button>
      </header>

      {/* Mobile Drawer Navigation Menu */}
      {isMobileMenuOpen && (
        <div className="md:hidden fixed inset-0 z-30 bg-background/95 flex flex-col p-6 space-y-6 pt-20">
          <nav className="flex flex-col gap-2">
            {navigation.map((item) => {
              const Icon = item.icon;
              const isActive = location.pathname === item.href;
              return (
                <Link
                  key={item.name}
                  to={item.href}
                  onClick={() => setIsMobileMenuOpen(false)}
                  className={`flex items-center gap-3 px-4 py-3 rounded-lg text-sm font-semibold transition-all ${
                    isActive 
                      ? 'bg-primary text-primary-foreground shadow-md' 
                      : 'hover:bg-secondary text-muted hover:text-foreground'
                  }`}
                >
                  <Icon className="h-5 w-5" />
                  {item.name}
                </Link>
              );
            })}
          </nav>
          
          <div className="border-t border-card-border pt-4 mt-auto">
            <div className="flex items-center justify-between mb-4">
              <span className="text-xs font-semibold text-muted tracking-wider uppercase">Theme</span>
              <div className="flex items-center gap-1 bg-secondary rounded-lg p-0.5 border border-card-border">
                <button 
                  onClick={() => setTheme('light')} 
                  className={`p-1.5 rounded-md ${theme === 'light' ? 'bg-card shadow-sm text-foreground' : 'text-muted'}`}
                >
                  <Sun className="h-4 w-4" />
                </button>
                <button 
                  onClick={() => setTheme('dark')} 
                  className={`p-1.5 rounded-md ${theme === 'dark' ? 'bg-card shadow-sm text-foreground' : 'text-muted'}`}
                >
                  <Moon className="h-4 w-4" />
                </button>
                <button 
                  onClick={() => setTheme('system')} 
                  className={`p-1.5 rounded-md ${theme === 'system' ? 'bg-card shadow-sm text-foreground' : 'text-muted'}`}
                >
                  <Laptop className="h-4 w-4" />
                </button>
              </div>
            </div>
            
            <button 
              onClick={handleLogout}
              className="flex items-center gap-3 w-full px-4 py-3 rounded-lg text-sm font-semibold text-danger hover:bg-rose-50 dark:hover:bg-rose-950/20 transition-all"
            >
              <LogOut className="h-5 w-5" />
              Logout
            </button>
          </div>
        </div>
      )}

      {/* Sidebar for Desktop Screen */}
      <aside className="hidden md:flex flex-col w-64 bg-card border-r border-card-border p-6 sticky top-0 h-screen overflow-y-auto">
        <div className="flex items-center gap-2 mb-8 px-2">
          <div className="bg-primary text-primary-foreground p-2 rounded-lg">
            <Sparkles className="h-6 w-6" />
          </div>
          <span className="font-bold tracking-tight text-xl">FinFlow</span>
          <span className="text-[10px] uppercase font-bold tracking-wider bg-accent text-accent-foreground px-1.5 py-0.5 rounded">
            v2
          </span>
        </div>

        <nav className="flex-1 flex flex-col gap-1">
          {navigation.map((item) => {
            const Icon = item.icon;
            const isActive = location.pathname === item.href;
            return (
              <Link
                key={item.name}
                to={item.href}
                className={`flex items-center gap-3 px-4 py-2.5 rounded-lg text-sm font-semibold transition-all ${
                  isActive 
                    ? 'bg-primary text-primary-foreground shadow-sm shadow-primary/20' 
                    : 'hover:bg-secondary text-muted hover:text-foreground'
                }`}
              >
                <Icon className="h-4 w-4" />
                {item.name}
              </Link>
            );
          })}
        </nav>

        {/* Sidebar Footer Controls */}
        <div className="border-t border-card-border pt-4 mt-6">
          <div className="flex items-center justify-between mb-4 px-2">
            <span className="text-[10px] font-bold text-muted tracking-wider uppercase">Appearance</span>
            <div className="flex items-center gap-0.5 bg-secondary rounded-lg p-0.5 border border-card-border">
              <button 
                onClick={() => setTheme('light')} 
                className={`p-1 rounded-md transition-all ${theme === 'light' ? 'bg-card shadow-sm text-primary' : 'text-muted hover:text-foreground'}`}
              >
                <Sun className="h-3.5 w-3.5" />
              </button>
              <button 
                onClick={() => setTheme('dark')} 
                className={`p-1 rounded-md transition-all ${theme === 'dark' ? 'bg-card shadow-sm text-primary' : 'text-muted hover:text-foreground'}`}
              >
                <Moon className="h-3.5 w-3.5" />
              </button>
              <button 
                onClick={() => setTheme('system')} 
                className={`p-1 rounded-md transition-all ${theme === 'system' ? 'bg-card shadow-sm text-primary' : 'text-muted hover:text-foreground'}`}
              >
                <Laptop className="h-3.5 w-3.5" />
              </button>
            </div>
          </div>

          <div className="flex items-center gap-3 p-2 rounded-lg bg-secondary/50 mb-4 border border-card-border/50">
            <div className="h-9 w-9 rounded-full bg-primary/10 text-primary font-bold flex items-center justify-center text-sm">
              {merchantName ? merchantName.substring(0, 2).toUpperCase() : 'M'}
            </div>
            <div className="flex-1 min-w-0">
              <p className="text-xs font-bold text-foreground truncate">{merchantName || 'Merchant'}</p>
              <p className="text-[10px] text-muted truncate">{merchantEmail || 'billing@merchant.com'}</p>
            </div>
          </div>

          <button 
            onClick={handleLogout}
            className="flex items-center gap-3 w-full px-4 py-2.5 rounded-lg text-sm font-semibold text-danger hover:bg-rose-50 dark:hover:bg-rose-950/20 transition-all"
          >
            <LogOut className="h-4 w-4" />
            Logout
          </button>
        </div>
      </aside>

      {/* Main Content Area */}
      <main className="flex-1 p-6 md:p-10 max-w-7xl mx-auto w-full overflow-x-hidden">
        {children}
      </main>
    </div>
  );
};
