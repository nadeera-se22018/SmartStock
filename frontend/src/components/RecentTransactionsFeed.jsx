import React from 'react';
import { formatCurrency, formatDateTime, formatTransactionType } from '../utils/formatters';
import { EmptyState } from './StateViews';

function getTypeTone(type) {
  const upper = String(type || '').toUpperCase();
  if (upper.includes('RETURN') || upper.includes('REFUND')) {
    return 'danger';
  }
  if (upper.includes('PURCHASE') || upper.includes('RECEIPT')) {
    return 'info';
  }
  if (upper.includes('SALE')) {
    return 'success';
  }
  return 'neutral';
}

export function RecentTransactionsFeed({
  transactions,
  currencyCode = 'USD',
  timezone = 'UTC',
  isLoading,
}) {
  return (
    <section className="panel" aria-label="Recent transactions">
      <div className="panel__header">
        <div>
          <h2 className="panel__title">Recent Transactions</h2>
          <p className="panel__subtitle">Latest sales, returns, and purchase activity</p>
        </div>
      </div>

      {isLoading && !transactions ? (
        <div className="feed-skeleton" aria-label="Loading recent transactions">
          {Array.from({ length: 5 }).map((_, index) => (
            <div key={index} className="skeleton skeleton--row" />
          ))}
        </div>
      ) : !transactions || transactions.length === 0 ? (
        <EmptyState
          title="No recent transactions"
          description="Completed sales, returns, and goods receipts in the selected range will appear here."
        />
      ) : (
        <ul className="tx-list">
          {transactions.map((tx) => (
            <li key={`${tx.transactionType}-${tx.referenceId}-${tx.occurredAt}`} className="tx-item">
              <div className="tx-item__main">
                <div className="tx-item__top">
                  <span className={`badge badge--${getTypeTone(tx.transactionType)}`}>
                    {formatTransactionType(tx.transactionType)}
                  </span>
                  <span className="tx-item__ref">{tx.referenceNumber || `#${tx.referenceId}`}</span>
                </div>
                <div className="tx-item__meta">
                  <span>{tx.actorUsername || 'system'}</span>
                  <span aria-hidden="true">·</span>
                  <span>{formatDateTime(tx.occurredAt, timezone)}</span>
                </div>
              </div>
              <div className="tx-item__right">
                <div className="tx-item__amount">{formatCurrency(tx.amount, currencyCode)}</div>
                <span className="status-pill">{tx.status || 'RECORDED'}</span>
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
