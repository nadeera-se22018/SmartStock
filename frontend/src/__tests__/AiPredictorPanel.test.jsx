import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { clearAuthToken } from '../api/authStorage';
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
    totalGrossSales: 10000.0,
    totalReturnsCredited: 1200.0,
    totalNetSales: 8800.0,
    completedSalesCount: 40,
    grossProfitEstimate: 3500.0,
    inventoryValuation: 25000.0,
    lowStockCount: 2,
    outOfStockCount: 1,
    outstandingPurchaseOrdersCount: 2,
    outstandingPurchaseOrdersValue: 3000.0,
  },
  recentTransactions: [],
};

const SAMPLE_TRENDS = {
  metadata: SAMPLE_DASHBOARD.metadata,
  groupBy: 'DAY',
  points: [
    { periodKey: '2026-04-07', periodStart: '2026-04-07', periodEnd: '2026-04-07', salesCount: 5, grossSales: 1000, discountTotal: 0, taxTotal: 0, returnsCredited: 0, netSales: 1000, amountCollected: 1000, refundsPaid: 0, netCollected: 1000 },
    { periodKey: '2026-04-08', periodStart: '2026-04-08', periodEnd: '2026-04-08', salesCount: 5, grossSales: 1000, discountTotal: 0, taxTotal: 0, returnsCredited: 0, netSales: 1000, amountCollected: 1000, refundsPaid: 0, netCollected: 1000 },
    { periodKey: '2026-04-09', periodStart: '2026-04-09', periodEnd: '2026-04-09', salesCount: 15, grossSales: 3400, discountTotal: 0, taxTotal: 0, returnsCredited: 0, netSales: 3400, amountCollected: 3400, refundsPaid: 0, netCollected: 3400 },
    { periodKey: '2026-04-10', periodStart: '2026-04-10', periodEnd: '2026-04-10', salesCount: 15, grossSales: 3400, discountTotal: 0, taxTotal: 0, returnsCredited: 0, netSales: 3400, amountCollected: 3400, refundsPaid: 0, netCollected: 3400 },
  ],
};

function sampleAiResponse(forecastDays = 7) {
  return {
    metadata: SAMPLE_DASHBOARD.metadata,
    forecastDays,
    model: 'STATISTICAL_TREND_V1',
    demandProjection: {
      projectedRevenue: forecastDays * 1100,
      projectedSalesCount: forecastDays * 5,
      averageDailyRevenue: 880,
      trendChangePercent: 24.5,
      trendDirection: 'UP',
      confidenceLevel: 'MEDIUM',
      activeSalesDays: 8,
      observedDays: 10,
    },
    reorderRecommendations: [
      {
        productId: 10,
        sku: 'SKU-OOS',
        productName: 'Coffee Beans',
        categoryName: 'Beverages',
        quantityOnHand: 0,
        reorderLevel: 10,
        averageDailyUnitsSold: 2.5,
        estimatedDaysUntilStockout: 0,
        recommendedReorderQuantity: 18,
        estimatedReorderCost: 144.0,
        urgency: 'CRITICAL',
        reason: 'Currently out of stock; immediate replenishment recommended.',
      },
    ],
    insights: [
      {
        category: 'INVENTORY',
        severity: 'CRITICAL',
        title: 'Out-of-stock SKUs impacting revenue',
        message: '1 active product is out of stock.',
        metricLabel: '1 out of stock',
      },
    ],
  };
}

function mockJsonResponse(body, status = 200) {
  return {
    ok: status >= 200 && status < 300,
    status,
    headers: new Headers({ 'content-type': 'application/json' }),
    json: async () => body,
  };
}

describe('AiPredictorPanel integration in DashboardPage', () => {
  afterEach(() => {
    clearAuthToken();
    vi.restoreAllMocks();
  });

  it('renders live AI demand forecast, reorder recommendations, insights, and switches forecast horizon', async () => {
    const user = userEvent.setup();
    const fetchMock = vi.fn((url) => {
      const urlStr = String(url);
      if (urlStr.includes('/api/dashboard/ai-insights')) {
        const match = urlStr.match(/forecastDays=(\d+)/);
        const days = match ? Number(match[1]) : 7;
        return Promise.resolve(mockJsonResponse(sampleAiResponse(days)));
      }
      if (urlStr.includes('/api/dashboard/sales-trends')) {
        return Promise.resolve(mockJsonResponse(SAMPLE_TRENDS));
      }
      return Promise.resolve(mockJsonResponse(SAMPLE_DASHBOARD));
    });
    vi.stubGlobal('fetch', fetchMock);

    render(<DashboardPage />);

    expect(await screen.findByText('Live Predictive Model')).toBeInTheDocument();
    expect(screen.getByText('$7,700.00')).toBeInTheDocument();
    expect(screen.getByText('Coffee Beans')).toBeInTheDocument();
    expect(screen.getByText('Out now')).toBeInTheDocument();
    expect(screen.getByText('Out-of-stock SKUs impacting revenue')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: '14D' }));

    await waitFor(() => {
      expect(
        fetchMock.mock.calls.some(([url]) => String(url).includes('/api/dashboard/ai-insights') && String(url).includes('forecastDays=14'))
      ).toBe(true);
    });
    expect(await screen.findByText('$15,400.00')).toBeInTheDocument();
  });

  it('falls back to client-side statistical model when AI endpoint fails and recovers on Retry Live Model', async () => {
    const user = userEvent.setup();
    let aiAttempts = 0;
    const fetchMock = vi.fn((url) => {
      const urlStr = String(url);
      if (urlStr.includes('/api/dashboard/ai-insights')) {
        aiAttempts += 1;
        if (aiAttempts === 1) {
          return Promise.resolve(
            mockJsonResponse({ title: 'Service Unavailable', detail: 'AI service overloaded' }, 503)
          );
        }
        return Promise.resolve(mockJsonResponse(sampleAiResponse(7)));
      }
      if (urlStr.includes('/api/dashboard/sales-trends')) {
        return Promise.resolve(mockJsonResponse(SAMPLE_TRENDS));
      }
      return Promise.resolve(mockJsonResponse(SAMPLE_DASHBOARD));
    });
    vi.stubGlobal('fetch', fetchMock);

    render(<DashboardPage />);

    expect(await screen.findByText('Local Fallback Model')).toBeInTheDocument();
    expect(screen.getByText(/Client-side statistical fallback active/i)).toBeInTheDocument();
    expect(screen.getByText(/CLIENT_STATISTICAL_FALLBACK/i)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Retry Live Model' }));

    expect(await screen.findByText('Live Predictive Model')).toBeInTheDocument();
    expect(screen.getByText('Coffee Beans')).toBeInTheDocument();
  });
});
