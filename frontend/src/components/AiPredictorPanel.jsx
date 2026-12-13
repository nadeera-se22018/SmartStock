import React from 'react';
import { formatCurrency, formatInteger } from '../utils/formatters';
import { EmptyState } from './StateViews';

const HORIZON_OPTIONS = [
  { days: 7, label: '7D' },
  { days: 14, label: '14D' },
  { days: 30, label: '30D' },
];

function formatQuantity(value) {
  const num = Number(value ?? 0);
  if (!Number.isFinite(num)) {
    return '0';
  }
  return Number.isInteger(num) ? String(num) : num.toFixed(2);
}

function severityTone(severity) {
  switch (String(severity || '').toUpperCase()) {
    case 'CRITICAL':
      return 'danger';
    case 'WARNING':
      return 'warning';
    case 'POSITIVE':
      return 'success';
    default:
      return 'info';
  }
}

function urgencyTone(urgency) {
  switch (String(urgency || '').toUpperCase()) {
    case 'CRITICAL':
      return 'danger';
    case 'HIGH':
      return 'warning';
    default:
      return 'info';
  }
}

function trendTone(direction) {
  if (direction === 'UP') return 'success';
  if (direction === 'DOWN') return 'danger';
  return 'neutral';
}

export function AiPredictorPanel({
  data,
  forecastDays,
  currencyCode = 'USD',
  isLoading,
  isFallback,
  fallbackReason,
  onForecastDaysChange,
  onRetryLive,
}) {
  const projection = data?.demandProjection;
  const recommendations = data?.reorderRecommendations ?? [];
  const insights = data?.insights ?? [];

  return (
    <section className="panel ai-panel" aria-label="AI Predictor and Insights">
      <div className="panel__header">
        <div>
          <div className="ai-panel__title-row">
            <h2 className="panel__title">AI Demand Predictor &amp; Insights</h2>
            <span className={`badge ${isFallback ? 'badge--warning' : 'badge--info'}`}>
              {isFallback ? 'Local Fallback Model' : 'Live Predictive Model'}
            </span>
          </div>
          <p className="panel__subtitle">
            {forecastDays}-day demand forecast, smart reorder guidance, and operational signals
          </p>
        </div>

        <div className="ai-panel__controls">
          <div className="segmented-control" role="group" aria-label="Forecast horizon">
            {HORIZON_OPTIONS.map((opt) => (
              <button
                key={opt.days}
                type="button"
                className={`segmented-control__btn ${forecastDays === opt.days ? 'is-active' : ''}`}
                aria-pressed={forecastDays === opt.days}
                onClick={() => onForecastDaysChange(opt.days)}
              >
                {opt.label}
              </button>
            ))}
          </div>
          {isFallback && onRetryLive && (
            <button type="button" className="btn btn--secondary" onClick={onRetryLive}>
              Retry Live Model
            </button>
          )}
        </div>
      </div>

      {isFallback && (
        <div className="ai-fallback-notice" role="status">
          <strong>Client-side statistical fallback active:</strong>{' '}
          {fallbackReason || 'Live AI insights endpoint is unavailable.'} Forecasts are computed locally from loaded
          dashboard metrics.
        </div>
      )}

      {isLoading && !data ? (
        <div className="ai-skeleton" aria-label="Loading AI insights">
          <div className="ai-forecast-grid">
            {Array.from({ length: 4 }).map((_, idx) => (
              <div key={idx} className="kpi-card kpi-card--skeleton" aria-hidden="true">
                <div className="skeleton skeleton--label" />
                <div className="skeleton skeleton--value" />
                <div className="skeleton skeleton--sub" />
              </div>
            ))}
          </div>
          <div className="skeleton skeleton--row" />
          <div className="skeleton skeleton--row" />
        </div>
      ) : !projection ? (
        <EmptyState
          title="No predictive data available"
          description="Load dashboard sales data to generate demand projections and reorder recommendations."
        />
      ) : (
        <>
          <div className="ai-forecast-grid">
            <article className="ai-metric-card">
              <span className="kpi-card__label">Projected Revenue ({forecastDays}d)</span>
              <strong className="ai-metric-card__value">
                {formatCurrency(projection.projectedRevenue, currencyCode)}
              </strong>
              <span className="kpi-card__subtext">
                Avg {formatCurrency(projection.averageDailyRevenue, currencyCode)} / day
              </span>
            </article>

            <article className="ai-metric-card">
              <span className="kpi-card__label">Projected Sales ({forecastDays}d)</span>
              <strong className="ai-metric-card__value">
                {formatInteger(projection.projectedSalesCount)}
              </strong>
              <span className="kpi-card__subtext">
                Based on {projection.activeSalesDays} active of {projection.observedDays} observed day(s)
              </span>
            </article>

            <article className="ai-metric-card">
              <span className="kpi-card__label">Demand Trend</span>
              <div className="ai-metric-card__inline">
                <span className={`badge badge--${trendTone(projection.trendDirection)}`}>
                  {projection.trendDirection}
                </span>
                <strong className="ai-metric-card__value">
                  {Number(projection.trendChangePercent) > 0 ? '+' : ''}
                  {Number(projection.trendChangePercent ?? 0).toFixed(2)}%
                </strong>
              </div>
              <span className="kpi-card__subtext">Second half vs. first half momentum</span>
            </article>

            <article className="ai-metric-card">
              <span className="kpi-card__label">Forecast Confidence</span>
              <div className="ai-metric-card__inline">
                <span
                  className={`badge ${
                    projection.confidenceLevel === 'HIGH'
                      ? 'badge--success'
                      : projection.confidenceLevel === 'MEDIUM'
                        ? 'badge--info'
                        : 'badge--warning'
                  }`}
                >
                  {projection.confidenceLevel}
                </span>
              </div>
              <span className="kpi-card__subtext">Model: {data.model}</span>
            </article>
          </div>

          {insights.length > 0 && (
            <div className="ai-insights-strip" aria-label="Actionable insights">
              {insights.map((insight, index) => (
                <div
                  key={`${insight.category}-${index}`}
                  className={`insight-card insight-card--${severityTone(insight.severity)}`}
                >
                  <div className="insight-card__top">
                    <span className={`badge badge--${severityTone(insight.severity)}`}>
                      {insight.category}
                    </span>
                    {insight.metricLabel && <span className="status-pill">{insight.metricLabel}</span>}
                  </div>
                  <div className="insight-card__title">{insight.title}</div>
                  <p className="insight-card__message">{insight.message}</p>
                </div>
              ))}
            </div>
          )}

          <div className="ai-reorder-section">
            <div className="ai-reorder-section__header">
              <h3 className="ai-reorder-section__title">Smart Reorder Recommendations</h3>
              <span className="panel__subtitle">
                {recommendations.length > 0
                  ? `${recommendations.length} SKU(s) prioritized by stockout risk`
                  : isFallback
                    ? 'SKU-level reorder quantities require the live backend endpoint'
                    : 'No SKUs currently require immediate replenishment'}
              </span>
            </div>

            {recommendations.length === 0 ? (
              <EmptyState
                title={isFallback ? 'Live SKU reorder list unavailable in fallback mode' : 'All stocked SKUs look healthy'}
                description={
                  isFallback
                    ? 'Retry the live AI endpoint to inspect per-SKU days-until-stockout and recommended reorder quantities.'
                    : 'No low-stock or out-of-stock products need replenishment for this horizon.'
                }
              />
            ) : (
              <div className="table-scroll">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>Product</th>
                      <th>Urgency</th>
                      <th className="num">On Hand / Reorder</th>
                      <th className="num">Avg Units/Day</th>
                      <th className="num">Est. Stockout</th>
                      <th className="num">Rec. Reorder Qty</th>
                      <th className="num">Est. Cost</th>
                    </tr>
                  </thead>
                  <tbody>
                    {recommendations.map((item) => (
                      <tr key={item.productId || item.sku}>
                        <td>
                          <div className="sku-cell">
                            <strong>{item.productName}</strong>
                            <span className="sku-cell__meta">
                              {item.sku}
                              {item.categoryName ? ` · ${item.categoryName}` : ''}
                            </span>
                          </div>
                        </td>
                        <td>
                          <span className={`badge badge--${urgencyTone(item.urgency)}`}>{item.urgency}</span>
                        </td>
                        <td className="num">
                          {formatQuantity(item.quantityOnHand)} / {formatQuantity(item.reorderLevel)}
                        </td>
                        <td className="num">{formatQuantity(item.averageDailyUnitsSold)}</td>
                        <td className="num">
                          {item.estimatedDaysUntilStockout === 0
                            ? 'Out now'
                            : item.estimatedDaysUntilStockout != null
                              ? `${item.estimatedDaysUntilStockout}d`
                              : '—'}
                        </td>
                        <td className="num strong">{formatQuantity(item.recommendedReorderQuantity)}</td>
                        <td className="num">{formatCurrency(item.estimatedReorderCost, currencyCode)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </>
      )}
    </section>
  );
}
