import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { clearAuthToken, getAuthToken, setAuthToken } from '../api/authStorage';
import { fetchDashboard, fetchSalesTrends } from '../api/dashboardApi';
import { AppHeader } from '../components/AppHeader';
import { AuthTokenModal } from '../components/AuthTokenModal';
import { FilterBar } from '../components/FilterBar';
import { KpiGrid } from '../components/KpiGrid';
import { RecentTransactionsFeed } from '../components/RecentTransactionsFeed';
import { SalesTrendPanel } from '../components/SalesTrendPanel';
import { ErrorBanner } from '../components/StateViews';
import { detectBrowserTimezone, getPresetDateRange } from '../utils/formatters';

export function DashboardPage() {
  const initialRange = useMemo(() => getPresetDateRange('30d'), []);

  const [token, setToken] = useState(() => getAuthToken());
  const [authModalOpen, setAuthModalOpen] = useState(false);

  const [activePreset, setActivePreset] = useState('30d');
  const [filters, setFilters] = useState({
    from: initialRange.from,
    to: initialRange.to,
    timezone: detectBrowserTimezone(),
    groupBy: 'DAY',
    recentLimit: 10,
  });

  const [dashboard, setDashboard] = useState(null);
  const [trends, setTrends] = useState(null);
  const [dashboardLoading, setDashboardLoading] = useState(true);
  const [trendsLoading, setTrendsLoading] = useState(true);
  const [dashboardError, setDashboardError] = useState(null);
  const [trendsError, setTrendsError] = useState(null);
  const [reloadCounter, setReloadCounter] = useState(0);

  const validationError = useMemo(() => {
    if (filters.from && filters.to && filters.from > filters.to) {
      return 'The "From" date must not be after the "To" date.';
    }
    return null;
  }, [filters.from, filters.to]);

  const loadDashboard = useCallback(async (currentFilters, signal) => {
    setDashboardLoading(true);
    setDashboardError(null);
    try {
      const data = await fetchDashboard({
        from: currentFilters.from,
        to: currentFilters.to,
        timezone: currentFilters.timezone,
        recentLimit: currentFilters.recentLimit,
        signal,
      });
      if (!signal?.aborted) {
        setDashboard(data);
      }
    } catch (error) {
      if (error?.name !== 'AbortError' && !signal?.aborted) {
        setDashboardError(error);
      }
    } finally {
      if (!signal?.aborted) {
        setDashboardLoading(false);
      }
    }
  }, []);

  const loadTrends = useCallback(async (currentFilters, signal) => {
    setTrendsLoading(true);
    setTrendsError(null);
    try {
      const data = await fetchSalesTrends({
        from: currentFilters.from,
        to: currentFilters.to,
        groupBy: currentFilters.groupBy,
        timezone: currentFilters.timezone,
        signal,
      });
      if (!signal?.aborted) {
        setTrends(data);
      }
    } catch (error) {
      if (error?.name !== 'AbortError' && !signal?.aborted) {
        setTrendsError(error);
      }
    } finally {
      if (!signal?.aborted) {
        setTrendsLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    if (validationError) {
      return undefined;
    }
    const controller = new AbortController();
    loadDashboard(filters, controller.signal);
    loadTrends(filters, controller.signal);
    return () => controller.abort();
  }, [filters, token, reloadCounter, validationError, loadDashboard, loadTrends]);

  const handleDateChange = (field, value) => {
    setActivePreset(null);
    setFilters((prev) => ({ ...prev, [field]: value }));
  };

  const handlePresetSelect = (presetKey) => {
    const range = getPresetDateRange(presetKey);
    setActivePreset(presetKey);
    setFilters((prev) => ({ ...prev, from: range.from, to: range.to }));
  };

  const handleTimezoneChange = (timezone) => {
    setFilters((prev) => ({ ...prev, timezone }));
  };

  const handleGroupByChange = (groupBy) => {
    setFilters((prev) => ({ ...prev, groupBy }));
  };

  const handleRecentLimitChange = (recentLimit) => {
    setFilters((prev) => ({ ...prev, recentLimit }));
  };

  const handleRefreshAll = () => {
    setReloadCounter((count) => count + 1);
  };

  const handleRetryDashboard = () => {
    loadDashboard(filters);
  };

  const handleRetryTrends = () => {
    loadTrends(filters);
  };

  const handleSaveToken = (nextToken) => {
    const saved = setAuthToken(nextToken);
    setToken(saved || null);
    setAuthModalOpen(false);
  };

  const handleClearToken = () => {
    clearAuthToken();
    setToken(null);
  };

  const currencyCode = dashboard?.metadata?.currencyCode || trends?.metadata?.currencyCode || 'USD';
  const effectiveTimezone = dashboard?.metadata?.timezone || filters.timezone;
  const isAnyLoading = dashboardLoading || trendsLoading;

  return (
    <div className="app-shell">
      <AppHeader
        token={token}
        metadata={dashboard?.metadata || trends?.metadata}
        onOpenAuth={() => setAuthModalOpen(true)}
      />

      <main className="page-container">
        <div className="page-heading">
          <div>
            <h1 className="page-heading__title">Operations Dashboard</h1>
            <p className="page-heading__subtitle">
              Real-time overview of net sales, gross profit, inventory health, and recent transactions.
            </p>
          </div>
          {dashboard?.metadata && (
            <div className="range-pill">
              {dashboard.metadata.from} to {dashboard.metadata.to} · {effectiveTimezone}
            </div>
          )}
        </div>

        <FilterBar
          filters={filters}
          activePreset={activePreset}
          isLoading={isAnyLoading}
          validationError={validationError}
          onDateChange={handleDateChange}
          onPresetSelect={handlePresetSelect}
          onTimezoneChange={handleTimezoneChange}
          onGroupByChange={handleGroupByChange}
          onRecentLimitChange={handleRecentLimitChange}
          onRefresh={handleRefreshAll}
        />

        {dashboardError && (
          <ErrorBanner
            title="Dashboard summary unavailable"
            error={dashboardError}
            onRetry={handleRetryDashboard}
            onOpenAuth={() => setAuthModalOpen(true)}
          />
        )}

        <KpiGrid
          kpis={dashboard?.kpis}
          currencyCode={currencyCode}
          isLoading={dashboardLoading}
        />

        <div className="dashboard-columns">
          <SalesTrendPanel
            trends={trends}
            groupBy={filters.groupBy}
            currencyCode={currencyCode}
            isLoading={trendsLoading}
            error={trendsError}
            onRetry={handleRetryTrends}
            onOpenAuth={() => setAuthModalOpen(true)}
          />

          <RecentTransactionsFeed
            transactions={dashboard?.recentTransactions}
            currencyCode={currencyCode}
            timezone={effectiveTimezone}
            isLoading={dashboardLoading}
          />
        </div>
      </main>

      <AuthTokenModal
        isOpen={authModalOpen}
        currentToken={token}
        onSave={handleSaveToken}
        onClear={handleClearToken}
        onClose={() => setAuthModalOpen(false)}
      />
    </div>
  );
}
