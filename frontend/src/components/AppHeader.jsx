import React from 'react';
import { isTokenExpired, parseJwtClaims } from '../api/authStorage';
import { formatDateTime } from '../utils/formatters';

export function AppHeader({ token, metadata, onOpenAuth }) {
  const claims = parseJwtClaims(token);
  const expired = token ? isTokenExpired(token) : false;
  const subject = claims?.sub || claims?.username || null;

  return (
    <header className="app-header">
      <div className="app-header__inner">
        <div className="app-brand">
          <div className="app-brand__mark" aria-hidden="true">SS</div>
          <div>
            <div className="app-brand__name">SmartStock</div>
            <div className="app-brand__subtitle">Operations &amp; Inventory Analytics</div>
          </div>
        </div>

        <nav className="app-nav" aria-label="Primary">
          <span className="app-nav__item app-nav__item--active" aria-current="page">
            Home / Dashboard
          </span>
        </nav>

        <div className="app-header__actions">
          {metadata?.generatedAt && (
            <span className="meta-pill" title="Last generated timestamp from backend">
              Updated {formatDateTime(metadata.generatedAt, metadata.timezone)} ({metadata.currencyCode || 'USD'})
            </span>
          )}

          <button
            type="button"
            className={`token-btn ${token ? (expired ? 'token-btn--warn' : 'token-btn--ok') : 'token-btn--missing'}`}
            onClick={onOpenAuth}
          >
            <span className="token-btn__dot" aria-hidden="true" />
            {token
              ? expired
                ? 'Token Expired'
                : subject
                  ? `JWT: ${subject}`
                  : 'Bearer Token Set'
              : 'Configure JWT Token'}
          </button>
        </div>
      </div>
    </header>
  );
}
