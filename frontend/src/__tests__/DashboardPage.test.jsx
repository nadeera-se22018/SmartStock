import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { clearAuthToken, setAuthToken } from '../api/authStorage';
import { DashboardPage } from '../pages/DashboardPage';

const SAMPLE_DASHBOARD = {
  metadata: {
    generatedAt: '2026-04-10T12:00:00Z',
    from: '2026-04-01',
    to: '2026-04-10',
    timezone: 'UTC',
    currencyCode: 'USD',
  },
  kpis: {
    totalGrossSales: 12500.5,
    totalReturnsCredited: 500.5,
    totalNetSales: 12000.0,
    completedSalesCount: 48,
    grossProfitEstimate: 4200.0,
    inventoryValuation: 38500.0,
    lowStockCount: 3,
    outOfStockCount: 1,
    outstandingPurchaseOrdersCount: 4,
    outstandingPurchaseOrdersValue: 6400.0,
  },
  recentTransactions: [
    {
      transactionType: 'SALE',
      referenceId: 101,
      referenceNumber: 'INV-000101',
      amount: 250.0,
      status: 'COMPLETED',
      actorUsername: 'manager',
      occurredAt: '2026-04-10T10:15:00Z',
    },
    {
      transactionType: 'SALES_RETURN',
      referenceId: 22,
      referenceNumber: 'RET-000022',
      amount: 45.0,
      status: 'COMPLETED',
      actorUsername: 'cashier',
      occurredAt: '2026-04-09T15:30:00Z',
    },
  ],
};

const SAMPLE_TRENDS = {
  metadata: {
    generatedAt: '2026-04-10T12:00:00Z',
    from: '2026-04-01',
    to: '2026-04-10',
    timezone: 'UTC',
    currencyCode: 'USD',
  },
  groupBy: 'DAY',
  points: [
    {
      periodKey: '2026-04-09',
      periodStart: '2026-04-09',
      periodEnd: '2026-04-09',
      salesCount: 20,
      grossSales: 5500.0,
      discountTotal: 100.0,
      taxTotal: 200.0,
      returnsCredited: 100.0,
      netSales: 5400.0,
      amountCollected: 5400.0,
      refundsPaid: 100.0,
      netCollected: 5300.0,
    },
    {
      periodKey: '2026-04-10',
      periodStart: '2026-04-10',
      periodEnd: '2026-04-10',
      salesCount: 28,
      grossSales: 7000.5,
      discountTotal: 150.0,
      taxTotal: 250.0,
      returnsCredited: 400.5,
      netSales: 6600.0,
      amountCollected: 6600.0,
      refundsPaid: 400.5,
      netCollected: 6199.5,
    },
  ],
};

function mockJsonResponse(body, status = 200) {
  return {
    ok: status >= 200 && status < 300,
    status,
    headers: new Headers({ 'content-type': 'application/json' }),
    json: async () => body,
  };
}

describe('DashboardPage', () => {
  afterEach(() => {
    clearAuthToken();
    vi.restoreAllMocks();
  });

  it('renders KPI cards, sales trends, and recent transactions from the backend endpoints', async () => {
    setAuthToken('sample-token');
    const fetchMock = vi.fn((url) => {
      if (String(url).includes('/api/dashboard/ai-insights')) {
        return Promise.resolve(mockJsonResponse({
          metadata: SAMPLE_DASHBOARD.metadata,
          forecastDays: 7,
          model: 'STATISTICAL_TREND_V1',
          demandProjection: {
            projectedRevenue: 8400,
            projectedSalesCount: 34,
            averageDailyRevenue: 1200,
            trendChangePercent: 8.5,
            trendDirection: 'UP',
            confidenceLevel: 'MEDIUM',
            activeSalesDays: 6,
            observedDays: 10,
          },
          reorderRecommendations: [],
          insights: [],
        }));
      }
      if (String(url).includes('/api/dashboard/sales-trends')) {
        return Promise.resolve(mockJsonResponse(SAMPLE_TRENDS));
      }
      return Promise.resolve(mockJsonResponse(SAMPLE_DASHBOARD));
    });
    vi.stubGlobal('fetch', fetchMock);

    render(<DashboardPage />);

    expect(await screen.findByText('$12,000.00')).toBeInTheDocument();
    expect(screen.getByText('48')).toBeInTheDocument();
    expect(screen.getByText('3 Low')).toBeInTheDocument();
    expect(screen.getByText('INV-000101')).toBeInTheDocument();
    expect(screen.getByText('RET-000022')).toBeInTheDocument();
    expect(screen.getByRole('img', { name: /net sales day trend chart/i })).toBeInTheDocument();
  });

  it('refetches sales trends when granularity changes to WEEK or MONTH', async () => {
    const user = userEvent.setup();
    const fetchMock = vi.fn((url) => {
      if (String(url).includes('/api/dashboard/sales-trends')) {
        const groupBy = String(url).includes('groupBy=WEEK') ? 'WEEK' : 'DAY';
        return Promise.resolve(mockJsonResponse({ ...SAMPLE_TRENDS, groupBy }));
      }
      return Promise.resolve(mockJsonResponse(SAMPLE_DASHBOARD));
    });
    vi.stubGlobal('fetch', fetchMock);

    render(<DashboardPage />);
    await screen.findByText('$12,000.00');

    await user.click(screen.getByRole('button', { name: 'Weekly' }));

    await waitFor(() => {
      expect(
        fetchMock.mock.calls.some(([url]) => String(url).includes('/api/dashboard/sales-trends') && String(url).includes('groupBy=WEEK'))
      ).toBe(true);
    });
  });

  it('shows empty states when no transactions or sales activity exist', async () => {
    const fetchMock = vi.fn((url) => {
      if (String(url).includes('/api/dashboard/sales-trends')) {
        return Promise.resolve(mockJsonResponse({ ...SAMPLE_TRENDS, points: [] }));
      }
      return Promise.resolve(mockJsonResponse({ ...SAMPLE_DASHBOARD, recentTransactions: [] }));
    });
    vi.stubGlobal('fetch', fetchMock);

    render(<DashboardPage />);

    expect(await screen.findByText(/No trend buckets returned/i)).toBeInTheDocument();
    expect(screen.getByText(/No recent transactions/i)).toBeInTheDocument();
  });

  it('displays error banner with retry button and recovers after retry', async () => {
    const user = userEvent.setup();
    let dashboardAttempts = 0;
    const fetchMock = vi.fn((url) => {
      if (String(url).includes('/api/dashboard/sales-trends')) {
        return Promise.resolve(mockJsonResponse(SAMPLE_TRENDS));
      }
      dashboardAttempts += 1;
      if (dashboardAttempts === 1) {
        return Promise.resolve(
          mockJsonResponse({ title: 'Service Unavailable', detail: 'Database busy' }, 503)
        );
      }
      return Promise.resolve(mockJsonResponse(SAMPLE_DASHBOARD));
    });
    vi.stubGlobal('fetch', fetchMock);

    render(<DashboardPage />);

    expect(await screen.findByText('Database busy')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Retry' }));

    expect(await screen.findByText('$12,000.00')).toBeInTheDocument();
  });
});
