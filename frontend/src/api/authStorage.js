const STORAGE_KEY = 'smartstock.auth.token';

export function getAuthToken() {
  try {
    const stored = window.localStorage.getItem(STORAGE_KEY);
    if (stored && stored.trim()) {
      return stored.trim();
    }
  } catch {
    // Ignore storage access errors in restricted environments
  }
  const envToken = import.meta.env?.VITE_AUTH_TOKEN;
  return typeof envToken === 'string' && envToken.trim() ? envToken.trim() : null;
}

export function setAuthToken(rawToken) {
  const normalized = normalizeToken(rawToken);
  try {
    if (!normalized) {
      window.localStorage.removeItem(STORAGE_KEY);
    } else {
      window.localStorage.setItem(STORAGE_KEY, normalized);
    }
  } catch {
    // Ignore storage access errors
  }
  return normalized;
}

export function clearAuthToken() {
  try {
    window.localStorage.removeItem(STORAGE_KEY);
  } catch {
    // Ignore storage access errors
  }
}

export function normalizeToken(rawToken) {
  if (typeof rawToken !== 'string') {
    return '';
  }
  const trimmed = rawToken.trim();
  if (!trimmed) {
    return '';
  }
  return trimmed.replace(/^Bearer\s+/i, '').trim();
}

export function parseJwtClaims(token) {
  const normalized = normalizeToken(token);
  if (!normalized) {
    return null;
  }
  const parts = normalized.split('.');
  if (parts.length !== 3) {
    return null;
  }
  try {
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
    const json = atob(padded);
    return JSON.parse(json);
  } catch {
    return null;
  }
}

export function isTokenExpired(token, nowMs = Date.now()) {
  const claims = parseJwtClaims(token);
  if (!claims || typeof claims.exp !== 'number') {
    return false;
  }
  return claims.exp * 1000 <= nowMs;
}
