export function buildClientFallbackInsights({ dashboard, trends, forecastDays = 7 }) {
  const points = Array.isArray(trends?.points) ? trends.points : [];
  const kpis = dashboard?.kpis || null;
  const metadata = dashboard?.metadata || trends?.metadata || null;

  const observedDays = computeObservedDays(metadata, points);
  let totalNetRevenue = 0;
  let totalSalesCount = 0;
  let activeSalesDays = 0;

  if (points.length > 0) {
    points.forEach((pt) => {
      const net = Number(pt.netSales ?? 0);
      const count = Number(pt.salesCount ?? 0);
      totalNetRevenue += net;
      totalSalesCount += count;
      if (count > 0 || net > 0) {
        activeSalesDays += 1;
      }
    });
  } else if (kpis) {
    totalNetRevenue = Number(kpis.totalNetSales ?? 0);
    totalSalesCount = Number(kpis.completedSalesCount ?? 0);
    activeSalesDays = totalSalesCount > 0 ? Math.min(observedDays, Math.max(1, Math.round(observedDays / 2))) : 0;
  }

  const avgDailyRevenue = Math.max(0, totalNetRevenue / observedDays);
  const avgDailySales = Math.max(0, totalSalesCount / observedDays);

  let trendChangePercent = 0;
  let blendedDailyRevenue = avgDailyRevenue;
  let blendedDailySales = avgDailySales;

  if (points.length >= 4) {
    const splitIndex = Math.floor(points.length / 2);
    const firstSlice = points.slice(0, splitIndex);
    const secondSlice = points.slice(splitIndex);

    const firstAvg =
      firstSlice.reduce((sum, pt) => sum + Number(pt.netSales ?? 0), 0) / Math.max(1, firstSlice.length);
    const secondAvg =
      secondSlice.reduce((sum, pt) => sum + Number(pt.netSales ?? 0), 0) / Math.max(1, secondSlice.length);
    const secondSalesAvg =
      secondSlice.reduce((sum, pt) => sum + Number(pt.salesCount ?? 0), 0) / Math.max(1, secondSlice.length);

    if (firstAvg > 0) {
      trendChangePercent = Number((((secondAvg - firstAvg) / firstAvg) * 100).toFixed(2));
    } else if (secondAvg > 0) {
      trendChangePercent = 100;
    }

    const scalePerBucket = points.length / observedDays;
    blendedDailyRevenue = Math.max(0, (secondAvg * 0.65 + (totalNetRevenue / points.length) * 0.35) * scalePerBucket);
    blendedDailySales = Math.max(0, (secondSalesAvg * 0.65 + (totalSalesCount / points.length) * 0.35) * scalePerBucket);
  }

  const trendDirection =
    trendChangePercent > 5 ? 'UP' : trendChangePercent < -5 ? 'DOWN' : 'STABLE';

  const confidenceLevel =
    activeSalesDays >= 14 ? 'HIGH' : activeSalesDays >= 5 ? 'MEDIUM' : 'LOW';

  const insights = [];

  if (kpis) {
    const outOfStock = Number(kpis.outOfStockCount ?? 0);
    const lowStock = Number(kpis.lowStockCount ?? 0);
    if (outOfStock > 0) {
      insights.push({
        category: 'INVENTORY',
        severity: 'CRITICAL',
        title: 'Out-of-stock SKUs impacting revenue',
        message: `${outOfStock} active product(s) are out of stock and ${lowStock} are at or below reorder levels.`,
        metricLabel: `${outOfStock} out of stock`,
      });
    } else if (lowStock > 0) {
      insights.push({
        category: 'INVENTORY',
        severity: 'WARNING',
        title: 'Low-stock products need replenishment',
        message: `${lowStock} active product(s) are currently at or below their reorder threshold.`,
        metricLabel: `${lowStock} low stock`,
      });
    } else {
      insights.push({
        category: 'INVENTORY',
        severity: 'POSITIVE',
        title: 'Inventory levels are healthy',
        message: 'All active products are currently above their reorder levels.',
        metricLabel: '0 stock alerts',
      });
    }

    const grossSales = Number(kpis.totalGrossSales ?? 0);
    const returnsCredited = Number(kpis.totalReturnsCredited ?? 0);
    if (grossSales > 0) {
      const returnRate = Number(((returnsCredited / grossSales) * 100).toFixed(2));
      if (returnRate >= 10) {
        insights.push({
          category: 'RETURNS',
          severity: 'WARNING',
          title: 'Elevated return rate detected',
          message: `Returns represent ${returnRate}% of gross sales in this period.`,
          metricLabel: `${returnRate}% return rate`,
        });
      } else if (returnRate > 0) {
        insights.push({
          category: 'RETURNS',
          severity: 'INFO',
          title: 'Return volume within normal range',
          message: `Returns account for ${returnRate}% of gross sales.`,
          metricLabel: `${returnRate}% return rate`,
        });
      }
    }

    const netSales = Number(kpis.totalNetSales ?? 0);
    const grossProfit = Number(kpis.grossProfitEstimate ?? 0);
    if (netSales > 0) {
      const marginPct = Number(((grossProfit / netSales) * 100).toFixed(2));
      insights.push({
        category: 'MARGIN',
        severity: marginPct < 15 ? 'WARNING' : marginPct >= 30 ? 'POSITIVE' : 'INFO',
        title:
          marginPct < 15
            ? 'Gross margin is compressed'
            : marginPct >= 30
              ? 'Strong gross margin performance'
              : 'Steady gross margin',
        message: `Estimated gross margin is ${marginPct}% over the selected date range.`,
        metricLabel: `${marginPct}% margin`,
      });
    }
  }

  if (activeSalesDays === 0) {
    insights.push({
      category: 'DEMAND',
      severity: 'INFO',
      title: 'Limited historical sales signal',
      message: 'No completed sales were observed in the selected period.',
      metricLabel: '0 active days',
    });
  } else if (trendDirection === 'UP') {
    insights.push({
      category: 'DEMAND',
      severity: 'POSITIVE',
      title: 'Upward sales momentum',
      message: `Recent period revenue is up ${trendChangePercent}% versus the earlier half.`,
      metricLabel: `+${trendChangePercent}% trend`,
    });
  } else if (trendDirection === 'DOWN') {
    insights.push({
      category: 'DEMAND',
      severity: 'WARNING',
      title: 'Downward sales trend',
      message: `Recent period revenue declined ${Math.abs(trendChangePercent)}% versus the earlier half.`,
      metricLabel: `${trendChangePercent}% trend`,
    });
  }

  return {
    metadata,
    forecastDays,
    model: 'CLIENT_STATISTICAL_FALLBACK',
    isFallback: true,
    demandProjection: {
      projectedRevenue: Number((blendedDailyRevenue * forecastDays).toFixed(4)),
      projectedSalesCount: Math.max(0, Math.round(blendedDailySales * forecastDays)),
      averageDailyRevenue: Number(avgDailyRevenue.toFixed(4)),
      trendChangePercent,
      trendDirection,
      confidenceLevel,
      activeSalesDays,
      observedDays,
    },
    reorderRecommendations: [],
    insights,
  };
}

function computeObservedDays(metadata, points) {
  if (metadata?.from && metadata?.to) {
    const start = new Date(`${metadata.from}T00:00:00Z`);
    const end = new Date(`${metadata.to}T00:00:00Z`);
    const diffDays = Math.round((end - start) / 86400000) + 1;
    if (Number.isFinite(diffDays) && diffDays >= 1) {
      return diffDays;
    }
  }
  return Math.max(1, points.length);
}
