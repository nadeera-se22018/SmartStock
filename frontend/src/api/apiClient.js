import { getAuthToken } from './authStorage';

export class ApiError extends Error {
  constructor(message, { status = 0, code = 'UNKNOWN_ERROR', title = null, fieldErrors = [] } = {}) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.title = title;
    this.fieldErrors = fieldErrors;
  }

  get isAuthError() {
    return this.status === 401 || this.status === 403;
  }
}

function getApiBaseUrl() {
  const base = import.meta.env?.VITE_API_BASE_URL;
  if (typeof base !== 'string' || !base.trim()) {
    return '';
  }
  return base.trim().replace(/\/+$/, '');
}

export function buildUrl(path, params = {}) {
  const normalizedPath = path.startsWith('/') ? path : `/${path}`;
  const searchParams = new URLSearchParams();

  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && String(value).trim() !== '') {
      searchParams.set(key, String(value).trim());
    }
  });

  const query = searchParams.toString();
  const baseUrl = getApiBaseUrl();
  return `${baseUrl}${normalizedPath}${query ? `?${query}` : ''}`;
}

export async function apiRequest(path, { method = 'GET', params, body, headers = {}, signal, token } = {}) {
  const resolvedToken = token !== undefined ? token : getAuthToken();
  const requestHeaders = {
    Accept: 'application/json',
    ...headers,
  };

  if (resolvedToken) {
    requestHeaders.Authorization = `Bearer ${resolvedToken}`;
  }

  let requestBody;
  if (body !== undefined) {
    requestHeaders['Content-Type'] = 'application/json';
    requestBody = JSON.stringify(body);
  }

  const url = buildUrl(path, params);

  let response;
  try {
    response = await fetch(url, {
      method,
      headers: requestHeaders,
      body: requestBody,
      signal,
    });
  } catch (error) {
    if (error?.name === 'AbortError') {
      throw error;
    }
    throw new ApiError(
      'Unable to reach the SmartStock API server. Check that the backend is running and accessible.',
      { status: 0, code: 'NETWORK_ERROR', title: 'Network Error' }
    );
  }

  const contentType = response.headers?.get?.('content-type') || '';
  const isJson = contentType.includes('application/json') || contentType.includes('+json');
  const payload = isJson ? await response.json().catch(() => null) : null;

  if (!response.ok) {
    const message = resolveErrorMessage(response.status, payload);
    throw new ApiError(message, {
      status: response.status,
      code: payload?.code || `HTTP_${response.status}`,
      title: payload?.title || null,
      fieldErrors: Array.isArray(payload?.fieldErrors) ? payload.fieldErrors : [],
    });
  }

  if (response.status === 204) {
    return null;
  }

  return payload;
}

function resolveErrorMessage(status, payload) {
  if (payload?.detail) {
    return payload.detail;
  }
  if (payload?.message) {
    return payload.message;
  }
  if (status === 401) {
    return 'Authentication required. Please configure a valid JWT bearer token.';
  }
  if (status === 403) {
    return 'Access denied. Dashboard analytics require an ADMIN or MANAGER role.';
  }
  if (status >= 500) {
    return 'The server encountered an unexpected error while loading dashboard data.';
  }
  return `Request failed with HTTP status ${status}.`;
}
