import React from 'react';
import { ArrowUpRight, ArrowDownRight, AlertTriangle, RefreshCw } from 'lucide-react';

// StatCard Component
interface StatCardProps {
  title: string;
  value: string | number;
  description?: string;
  trend?: {
    value: number;
    isPositive: boolean;
  };
  icon?: React.ReactNode;
  isLoading?: boolean;
}

export const StatCard: React.FC<StatCardProps> = ({
  title,
  value,
  description,
  trend,
  icon,
  isLoading
}) => {
  if (isLoading) {
    return (
      <div className="bg-card border border-card-border p-6 rounded-lg animate-pulse">
        <div className="h-4 bg-muted/20 w-1/3 rounded mb-4" />
        <div className="h-8 bg-muted/20 w-2/3 rounded mb-2" />
        <div className="h-4 bg-muted/20 w-1/2 rounded" />
      </div>
    );
  }

  return (
    <div className="bg-card border border-card-border p-6 rounded-lg shadow-sm hover:shadow-md transition-shadow relative overflow-hidden group">
      <div className="flex justify-between items-start">
        <div>
          <p className="text-sm font-semibold text-muted tracking-wide uppercase">{title}</p>
          <h3 className="text-2xl font-bold text-foreground mt-2 tracking-tight">{value}</h3>
        </div>
        {icon && (
          <div className="p-3 rounded-lg bg-secondary text-primary group-hover:bg-primary group-hover:text-primary-foreground transition-colors duration-300">
            {icon}
          </div>
        )}
      </div>

      {(trend || description) && (
        <div className="flex items-center gap-2 mt-4 text-xs">
          {trend && (
            <span
              className={`flex items-center font-semibold px-2 py-0.5 rounded-full ${
                trend.isPositive
                  ? 'bg-emerald-50 text-emerald-700 dark:bg-emerald-950/30 dark:text-emerald-400'
                  : 'bg-rose-50 text-rose-700 dark:bg-rose-950/30 dark:text-rose-400'
              }`}
            >
              {trend.isPositive ? <ArrowUpRight className="h-3 w-3 mr-0.5" /> : <ArrowDownRight className="h-3 w-3 mr-0.5" />}
              {trend.value}%
            </span>
          )}
          {description && <span className="text-muted font-medium">{description}</span>}
        </div>
      )}
    </div>
  );
};

// StatusBadge Component
interface StatusBadgeProps {
  status: string;
}

export const StatusBadge: React.FC<StatusBadgeProps> = ({ status }) => {
  const normalized = status.toUpperCase();

  let styles = 'bg-secondary text-secondary-foreground border-slate-300';
  if (normalized === 'SETTLED' || normalized === 'SUCCESS' || normalized === 'COMPLETED' || normalized === 'ACTIVE') {
    styles = 'bg-emerald-50 border-emerald-200 text-emerald-800 dark:bg-emerald-950/30 dark:border-emerald-900/50 dark:text-emerald-400';
  } else if (normalized === 'FAILED' || normalized === 'ERROR') {
    styles = 'bg-rose-50 border-rose-200 text-rose-800 dark:bg-rose-950/30 dark:border-rose-900/50 dark:text-rose-400';
  } else if (normalized === 'PENDING' || normalized === 'PROCESSING') {
    styles = 'bg-amber-50 border-amber-200 text-amber-800 dark:bg-amber-950/30 dark:border-amber-900/50 dark:text-amber-400';
  }

  return (
    <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold border ${styles}`}>
      {normalized}
    </span>
  );
};

// SectionHeader Component
interface SectionHeaderProps {
  title: string;
  description?: string;
  actions?: React.ReactNode;
}

export const SectionHeader: React.FC<SectionHeaderProps> = ({ title, description, actions }) => {
  return (
    <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4 mb-6">
      <div>
        <h2 className="text-2xl font-bold tracking-tight text-foreground">{title}</h2>
        {description && <p className="text-sm text-muted mt-1">{description}</p>}
      </div>
      {actions && <div className="flex items-center gap-3">{actions}</div>}
    </div>
  );
};

// EmptyState Component
interface EmptyStateProps {
  title: string;
  description: string;
  action?: React.ReactNode;
}

export const EmptyState: React.FC<EmptyStateProps> = ({ title, description, action }) => {
  return (
    <div className="flex flex-col items-center justify-center p-12 text-center bg-card border border-card-border rounded-lg shadow-sm">
      <div className="p-4 bg-secondary rounded-full text-muted mb-4">
        <AlertTriangle className="h-8 w-8" />
      </div>
      <h3 className="text-lg font-bold text-foreground mb-2">{title}</h3>
      <p className="text-sm text-muted max-w-sm mb-6">{description}</p>
      {action && action}
    </div>
  );
};

// LoadingSkeleton Component
export const LoadingSkeleton: React.FC = () => {
  return (
    <div className="space-y-4 w-full">
      <div className="h-8 bg-muted/20 rounded w-1/4 animate-pulse" />
      <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
        <div className="h-32 bg-muted/20 rounded-lg animate-pulse" />
        <div className="h-32 bg-muted/20 rounded-lg animate-pulse" />
        <div className="h-32 bg-muted/20 rounded-lg animate-pulse" />
      </div>
      <div className="h-64 bg-muted/20 rounded-lg animate-pulse" />
    </div>
  );
};

// ErrorCard Component
interface ErrorCardProps {
  title?: string;
  message: string;
  onRetry?: () => void;
}

export const ErrorCard: React.FC<ErrorCardProps> = ({
  title = "An Error Occurred",
  message,
  onRetry
}) => {
  return (
    <div className="bg-rose-50 dark:bg-rose-950/20 border border-rose-200 dark:border-rose-900/50 rounded-lg p-6 max-w-2xl mx-auto my-8">
      <div className="flex items-start gap-4">
        <div className="p-2 bg-rose-100 dark:bg-rose-900 text-rose-700 dark:text-rose-300 rounded-full">
          <AlertTriangle className="h-6 w-6" />
        </div>
        <div className="flex-1">
          <h3 className="text-lg font-bold text-rose-900 dark:text-rose-200">{title}</h3>
          <p className="text-sm text-rose-700 dark:text-rose-300 mt-2 font-medium">{message}</p>
          {onRetry && (
            <button
              onClick={onRetry}
              className="mt-4 inline-flex items-center gap-2 px-4 py-2 border border-rose-300 dark:border-rose-800 text-rose-800 dark:text-rose-200 hover:bg-rose-100 dark:hover:bg-rose-900/50 rounded-md text-sm font-semibold transition-colors"
            >
              <RefreshCw className="h-4 w-4 animate-spin-hover" />
              Try Again
            </button>
          )}
        </div>
      </div>
    </div>
  );
};
