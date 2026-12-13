import React from 'react';

export function ErrorBanner({ title = 'Unable to load data', error, onRetry, onOpenAuth }) {
  if (!error) {
    return null;
  }

  return (
    <div className="state-banner state-banner--error" role="alert">
      <div className="state-banner__body">
        <div className="state-banner__icon" aria-hidden="true">!</div>
        <div>
          <h3 className="state-banner__title">{error.title || title}</h3>
          <p className="state-banner__message">{error.message}</p>
          {Array.isArray(error.fieldErrors) && error.fieldErrors.length > 0 && (
            <ul className="state-banner__details">
              {error.fieldErrors.map((fe, idx) => (
                <li key={`${fe.field}-${idx}`}>
                  <strong>{fe.field}:</strong> {fe.message}
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>
      <div className="state-banner__actions">
        {error.isAuthError && onOpenAuth && (
          <button type="button" className="btn btn--secondary" onClick={onOpenAuth}>
            Set Bearer Token
          </button>
        )}
        {onRetry && (
          <button type="button" className="btn btn--primary" onClick={onRetry}>
            Retry
          </button>
        )}
      </div>
    </div>
  );
}

export function EmptyState({ title, description, actionLabel, onAction }) {
  return (
    <div className="empty-state" role="status">
      <div className="empty-state__badge" aria-hidden="true">0</div>
      <h3 className="empty-state__title">{title}</h3>
      <p className="empty-state__description">{description}</p>
      {actionLabel && onAction && (
        <button type="button" className="btn btn--secondary" onClick={onAction}>
          {actionLabel}
        </button>
      )}
    </div>
  );
}
