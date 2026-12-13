import React from 'react';
import { formatCurrency, formatInteger } from '../utils/formatters';

export function KpiGrid({ kpis, currencyCode = 'USD', isLoading }) {
  if (isLoading && !kpis) {
    return (
      <section className="kpi-grid" aria-label="Key performance indicators loading">
        {Array.from({ length: 6 }).map((_, index) => (
          <div key={index} className="kpi-card kpi-card--skeleton" aria-hidden="true">
            <div className="skeleton skeleton--label" />
            <div className="skeleton skeleton--value" />
            <div className="skeleton skeleton--sub" />
          </div>
        ))}
      </section>
    );
  }

  if (!kpis) {
    return null;
  }

  const cards = [
    {
      id: 'net-sales',
      label: 'Net Sales',
      value: formatCurrency(kpis.totalNetSales, currencyCode),
      subtext: `Gross ${formatCurrency(kpis.totalGrossSales, currencyCode)} · Returns ${formatCurrency(kpis.totalReturnsCredited, currencyCode)}`,
      tone: 'primary',
    },
    {
      id: 'completed-sales',
      label: 'Completed Sales',
      value: formatInteger(kpis.completedSalesCount),
      subtext: 'Non-cancelled sales in range',
      tone: 'neutral',
    },
    {
      id: 'gross-profit',
      label: 'Gross Profit Estimate',
      value: formatCurrency(kpis.grossProfitEstimate, currencyCode),
      subtext: 'Net revenue minus cost of goods sold',
      tone: Number(kpis.grossProfitEstimate) >= 0 ? 'success' : 'danger',
    },
    {
      id: 'inventory-valuation',
      label: 'Inventory Valuation',
      value: formatCurrency(kpis.inventoryValuation, currencyCode),
      subtext: 'Current on-hand stock at cost',
      tone: 'neutral',
    },
    {
      id: 'stock-alerts',
      label: 'Stock Alerts',
      value: `${formatInteger(kpis.lowStockCount)} Low`,
      subtext: `${formatInteger(kpis.outOfStockCount)} out of stock`,
      tone: Number(kpis.outOfStockCount) > 0 ? 'danger' : Number(kpis.lowStockCount) > 0 ? 'warning' : 'success',
    },
    {
      id: 'outstanding-pos',
      label: 'Outstanding POs',
      value: formatInteger(kpis.outstandingPurchaseOrdersCount),
      subtext: `Open value ${formatCurrency(kpis.outstandingPurchaseOrdersValue, currencyCode)}`,
      tone: 'info',
    },
  ];

  return (
    <section className="kpi-grid" aria-label="Key performance indicators">
      {cards.map((card) => (
        <article key={card.id} className={`kpi-card kpi-card--${card.tone}`}>
          <div className="kpi-card__label">{card.label}</div>
          <div className="kpi-card__value">{card.value}</div>
          <div className="kpi-card__subtext">{card.subtext}</div>
        </article>
      ))}
    </section>
  );
}
