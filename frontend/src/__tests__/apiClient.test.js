import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError, apiRequest, buildUrl } from '../api/apiClient';
import { clearAuthToken, setAuthToken } from '../api/authStorage';

describe('apiClient', () => {
  afterEach(() => {
    clearAuthToken();
    vi.restoreAllMocks();
  });

  it('builds URLs omitting empty parameters', () => {
    const url = buildUrl('/api/dashboard/sales-trends', {
      from: '2026-04-01',
      to: '2026-04-30',
      groupBy: 'WEEK',
      timezone: '',
      unused: undefined,
    });
    expect(url).toBe('/api/dashboard/sales-trends?from=2026-04-01&to=2026-04-30&groupBy=WEEK');
  });

  it('attaches Bearer token from storage and returns parsed JSON', async () => {
    setAuthToken('Bearer test-jwt-token');
    const fetchMock = vi.fn().mockResolvedValue({
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({ status: 'ok' }),
    });
    vi.stubGlobal('fetch', fetchMock);

    const data = await apiRequest('/api/dashboard', { params: { timezone: 'UTC' } });

    expect(data).toEqual({ status: 'ok' });
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/dashboard?timezone=UTC',
      expect.objectContaining({
        method: 'GET',
        headers: expect.objectContaining({
          Authorization: 'Bearer test-jwt-token',
          Accept: 'application/json',
        }),
      })
    );
  });

  it('parses Spring Boot ErrorResponse into ApiError', async () => {
    const fetchMock = vi.fn().mockResolvedValue({
      ok: false,
      status: 401,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({
        title: 'Unauthorized',
        code: 'AUTH_REQUIRED',
        detail: 'JWT token is missing or invalid.',
        fieldErrors: [],
      }),
    });
    vi.stubGlobal('fetch', fetchMock);

    await expect(apiRequest('/api/dashboard')).rejects.toMatchObject({
      name: 'ApiError',
      status: 401,
      code: 'AUTH_REQUIRED',
      message: 'JWT token is missing or invalid.',
      isAuthError: true,
    });
  });
});
