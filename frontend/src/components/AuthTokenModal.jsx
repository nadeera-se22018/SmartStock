import React, { useEffect, useState } from 'react';
import { isTokenExpired, normalizeToken, parseJwtClaims } from '../api/authStorage';

export function AuthTokenModal({ isOpen, currentToken, onSave, onClear, onClose }) {
  const [draft, setDraft] = useState(currentToken || '');

  useEffect(() => {
    if (isOpen) {
      setDraft(currentToken || '');
    }
  }, [isOpen, currentToken]);

  if (!isOpen) {
    return null;
  }

  const normalized = normalizeToken(draft);
  const claims = parseJwtClaims(normalized);
  const expired = normalized ? isTokenExpired(normalized) : false;

  const handleSubmit = (event) => {
    event.preventDefault();
    onSave(normalized);
  };

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="auth-modal-title">
      <div className="modal-card">
        <div className="modal-card__header">
          <div>
            <h2 id="auth-modal-title" className="modal-card__title">JWT Bearer Authentication</h2>
            <p className="modal-card__subtitle">
              Dashboard endpoints require an authenticated <code>ADMIN</code> or <code>MANAGER</code> JWT token.
            </p>
          </div>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Close authentication modal">
            ×
          </button>
        </div>

        <form onSubmit={handleSubmit} className="modal-card__form">
          <label htmlFor="jwt-token-input" className="field-label">
            Bearer Token (with or without &ldquo;Bearer &rdquo; prefix)
          </label>
          <textarea
            id="jwt-token-input"
            className="token-textarea"
            rows={4}
            placeholder="eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
            value={draft}
            onChange={(event) => setDraft(event.target.value)}
          />

          {claims && (
            <div className={`claims-preview ${expired ? 'claims-preview--expired' : ''}`}>
              <div>
                <strong>Subject:</strong> {claims.sub || '—'}
              </div>
              {claims.roles && (
                <div>
                  <strong>Roles:</strong> {Array.isArray(claims.roles) ? claims.roles.join(', ') : String(claims.roles)}
                </div>
              )}
              {typeof claims.exp === 'number' && (
                <div>
                  <strong>Expires:</strong> {new Date(claims.exp * 1000).toLocaleString()}
                  {expired ? ' (Expired)' : ''}
                </div>
              )}
            </div>
          )}

          <div className="modal-card__footer">
            <button
              type="button"
              className="btn btn--ghost"
              onClick={() => {
                setDraft('');
                onClear();
              }}
            >
              Clear Token
            </button>
            <div className="modal-card__footer-right">
              <button type="button" className="btn btn--secondary" onClick={onClose}>
                Cancel
              </button>
              <button type="submit" className="btn btn--primary">
                Save &amp; Reload
              </button>
            </div>
          </div>
        </form>
      </div>
    </div>
  );
}
