import React, { useMemo, useState } from 'react';
import {
  formatCompactCurrency,
  formatCurrency,
  formatInteger,
  formatPeriodLabel,
} from '../utils/formatters';
import { EmptyState, ErrorBanner } from './StateViews';

export function SalesTrendPanel({
  trends,
  groupBy,
  currencyCode = 'USD',
  isLoading,
  error,
  onRetry,
  onOpenAuth,
}) {
  const [viewMode, setViewMode] = useState('both');
  const [hoveredIndex, setHoveredIndex] = useState(null);

  const points = trends?.points ?? [];
  const effectiveGroupBy = trends?.groupBy || groupBy || 'DAY';

  const summary = useMemo(() => {
    return points.reduce(
      (acc, point) => ({
        netSales: acc.netSales + Number(point.netSales ?? 0),
        grossSales: acc.grossSales + Number(point.grossSales ?? 0),
        returnsCredited: acc.returnsCredited + Number(point.returnsCredited ?? 0),
        salesCount: acc.salesCount + Number(point.salesCount ?? 0),
        netCollected: acc.netCollected + Number(point.netCollected ?? 0),
      }),
      { netSales: 0, grossSales: 0, returnsCredited: 0, salesCount: 0, netCollected: 0 }
    );
  }, [points]);

  const maxNetSales = useMemo(() => {
    const maxVal = points.reduce((max, pt) => Math.max(max, Math.abs(Number(pt.netSales ?? 0))), 0);
    return maxVal > 0 ? maxVal : 1;
  }, [points]);

  const hasSalesActivity = points.some(
    (pt) => Number(pt.salesCount ?? 0) > 0 || Number(pt.grossSales ?? 0) > 0 || Number(pt.netSales ?? 0) !== 0
  );

  return (
    <section className="panel" aria-label="Sales trends">
      <div className="panel__header">
        <div>
          <h2 className="panel__title">Sales Trend</h2>
          <p className="panel__subtitle">
            Grouped by <strong>{effectiveGroupBy}</strong> · {formatInteger(summary.salesCount)} sales ·{' '}
            {formatCurrency(summary.netSales, currencyCode)} net
          </p>
        </div>

        <div className="segmented-control" role="group" aria-label="Trend display mode">
          <button
            type="button"
            className={`segmented-control__btn ${viewMode === 'both' ? 'is-active' : ''}`}
            onClick={() => setViewMode('both')}
          >
            Chart + List
          </button>
          <button
            type="button"
            className={`segmented-control__btn ${viewMode === 'chart' ? 'is-active' : ''}`}
            onClick={() => setViewMode('chart')}
          >
            Chart
          </button>
          <button
            type="button"
            className={`segmented-control__btn ${viewMode === 'table' ? 'is-active' : ''}`}
            onClick={() => setViewMode('table')}
          >
            List
          </button>
        </div>
      </div>

      {error && (
        <ErrorBanner
          title="Sales trends unavailable"
          error={error}
          onRetry={onRetry}
          onOpenAuth={onOpenAuth}
        />
      )}

      {isLoading && !trends ? (
        <div className="trend-skeleton" aria-label="Loading sales trends">
          <div className="skeleton skeleton--chart" />
          <div className="skeleton skeleton--row" />
          <div className="skeleton skeleton--row" />
        </div>
      ) : !error && points.length === 0 ? (
        <EmptyState
          title="No trend buckets returned"
          description="Try widening the date range or switching granularity to inspect sales activity."
        />
      ) : !error && !hasSalesActivity ? (
        <EmptyState
          title="No sales recorded in this period"
          description={`Zero sales activity across ${points.length} ${effectiveGroupBy.toLowerCase()} bucket(s) in the selected range.`}
        />
      ) : !error ? (
        <>
          {(viewMode === 'both' || viewMode === 'chart') && (
            <div className="trend-chart-wrapper">
              <div className="trend-chart" role="img" aria-label={`Net sales ${effectiveGroupBy.toLowerCase()} trend chart`}>
                {points.map((point, index) => {
                  const netValue = Number(point.netSales ?? 0);
                  const heightPercent = Math.max(4, Math.round((Math.abs(netValue) / maxNetSales) * 100));
                  const label = formatPeriodLabel(point, effectiveGroupBy);
                  const isHovered = hoveredIndex === index;

                  return (
                    <div
                      key={point.periodKey || index}
                      className={`trend-bar-col ${isHovered ? 'is-hovered' : ''}`}
                      onMouseEnter={() => setHoveredIndex(index)}
                      onMouseLeave={() => setHoveredIndex(null)}
                    >
                      <div className="trend-bar-track">
                        <div
                          className={`trend-bar ${netValue < 0 ? 'trend-bar--negative' : ''}`}
                          style={{ height: `${heightPercent}%` }}
                          title={`${label}: ${formatCurrency(netValue, currencyCode)} (${formatInteger(point.salesCount)} sales)`}
                        />
                      </div>
                      <span className="trend-bar-value">{formatCompactCurrency(netValue, currencyCode)}</span>
                      <span className="trend-bar-label">{label}</span>
                    </div>
                  );
                })}
              </div>

              {hoveredIndex !== null && points[hoveredIndex] && (
                <div className="trend-tooltip" role="status">
                  <strong>{formatPeriodLabel(points[hoveredIndex], effectiveGroupBy)}</strong>
                  <span>Net: {formatCurrency(points[hoveredIndex].netSales, currencyCode)}</span>
                  <span>Gross: {formatCurrency(points[hoveredIndex].grossSales, currencyCode)}</span>
                  <span>Returns: {formatCurrency(points[hoveredIndex].returnsCredited, currencyCode)}</span>
                  <span>Collected: {formatCurrency(points[hoveredIndex].netCollected, currencyCode)}</span>
                  <span>Sales: {formatInteger(points[hoveredIndex].salesCount)}</span>
                </div>
              )}
            </div>
          )}

          {(viewMode === 'both' || viewMode === 'table') && (
            <div className="table-scroll">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Period</th>
                    <th className="num">Sales</th>
                    <th className="num">Gross Sales</th>
                    <th className="num">Returns</th>
                    <th className="num">Net Sales</th>
                    <th className="num">Net Collected</th>
                  </tr>
                </thead>
                <tbody>
                  {points.map((point) => (
                    <tr key={point.periodKey}>
                      <td>{formatPeriodLabel(point, effectiveGroupBy)}</td>
                      <td className="num">{formatInteger(point.salesCount)}</td>
                      <td className="num">{formatCurrency(point.grossSales, currencyCode)}</td>
                      <td className="num">{formatCurrency(point.returnsCredited, currencyCode)}</td>
                      <td className="num strong">{formatCurrency(point.netSales, currencyCode)}</td>
                      <td className="num">{formatCurrency(point.netCollected, currencyCode)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </>
      ) : null}
    </section>
  );
}
