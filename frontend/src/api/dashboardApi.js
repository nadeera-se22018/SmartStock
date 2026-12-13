import { apiRequest } from './apiClient';

export function fetchDashboard({ from, to, timezone, recentLimit, signal } = {}) {
  return apiRequest('/api/dashboard', {
    params: {
      from,
      to,
      timezone,
      recentLimit,
    },
    signal,
  });
}

export function fetchSalesTrends({ from, to, groupBy = 'DAY', timezone, signal } = {}) {
  return apiRequest('/api/dashboard/sales-trends', {
    params: {
      from,
      to,
      groupBy,
      timezone,
    },
    signal,
  });
}
