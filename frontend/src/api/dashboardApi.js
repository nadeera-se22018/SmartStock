import { ApiError, apiRequest } from './apiClient';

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

export async function fetchAiInsights({
  from,
  to,
  timezone,
  forecastDays = 7,
  timeoutMs = 8000,
  signal,
} = {}) {
  const timeoutController = new AbortController();
  let timedOut = false;

  const onExternalAbort = () => timeoutController.abort();
  if (signal) {
    if (signal.aborted) {
      timeoutController.abort();
    } else {
      signal.addEventListener('abort', onExternalAbort, { once: true });
    }
  }

  const timerId = setTimeout(() => {
    timedOut = true;
    timeoutController.abort();
  }, timeoutMs);

  try {
    return await apiRequest('/api/dashboard/ai-insights', {
      params: {
        from,
        to,
        timezone,
        forecastDays,
      },
      signal: timeoutController.signal,
    });
  } catch (error) {
    if (timedOut) {
      throw new ApiError('AI insights request timed out. Using local statistical fallback.', {
        status: 408,
        code: 'REQUEST_TIMEOUT',
        title: 'Request Timeout',
      });
    }
    throw error;
  } finally {
    clearTimeout(timerId);
    if (signal) {
      signal.removeEventListener('abort', onExternalAbort);
    }
  }
}
