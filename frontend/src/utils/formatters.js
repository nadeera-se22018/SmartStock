export const GRANULARITY_OPTIONS = [
  { value: 'DAY', label: 'Daily' },
  { value: 'WEEK', label: 'Weekly' },
  { value: 'MONTH', label: 'Monthly' },
];

export const COMMON_TIMEZONES = [
  'UTC',
  'Asia/Colombo',
  'America/New_York',
  'America/Chicago',
  'America/Los_Angeles',
  'Europe/London',
  'Europe/Berlin',
  'Asia/Dubai',
  'Asia/Singapore',
  'Asia/Tokyo',
  'Australia/Sydney',
];

export function detectBrowserTimezone() {
  try {
    const tz = Intl.DateTimeFormat().resolvedOptions().timeZone;
    return tz || 'UTC';
  } catch {
    return 'UTC';
  }
}

export function getTimezoneOptions(currentTimezone) {
  const set = new Set([currentTimezone, detectBrowserTimezone(), ...COMMON_TIMEZONES].filter(Boolean));
  return Array.from(set);
}

export function toIsoDate(date) {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

export function getPresetDateRange(presetKey, now = new Date()) {
  const end = new Date(now.getFullYear(), now.getMonth(), now.getDate());
  const start = new Date(end);

  switch (presetKey) {
    case '7d':
      start.setDate(end.getDate() - 6);
      break;
    case '90d':
      start.setDate(end.getDate() - 89);
      break;
    case 'mtd':
      start.setDate(1);
      break;
    case '30d':
    default:
      start.setDate(end.getDate() - 29);
      break;
  }

  return {
    from: toIsoDate(start),
    to: toIsoDate(end),
  };
}

export function formatCurrency(value, currencyCode = 'USD') {
  const numeric = Number(value ?? 0);
  const safeNumber = Number.isFinite(numeric) ? numeric : 0;
  try {
    return new Intl.NumberFormat('en-US', {
      style: 'currency',
      currency: currencyCode || 'USD',
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    }).format(safeNumber);
  } catch {
    return `${currencyCode || 'USD'} ${safeNumber.toFixed(2)}`;
  }
}

export function formatCompactCurrency(value, currencyCode = 'USD') {
  const numeric = Number(value ?? 0);
  const safeNumber = Number.isFinite(numeric) ? numeric : 0;
  try {
    return new Intl.NumberFormat('en-US', {
      style: 'currency',
      currency: currencyCode || 'USD',
      notation: 'compact',
      maximumFractionDigits: 1,
    }).format(safeNumber);
  } catch {
    return formatCurrency(safeNumber, currencyCode);
  }
}

export function formatInteger(value) {
  const numeric = Number(value ?? 0);
  const safeNumber = Number.isFinite(numeric) ? numeric : 0;
  return new Intl.NumberFormat('en-US', { maximumFractionDigits: 0 }).format(safeNumber);
}

export function formatDateTime(isoTimestamp, timezone = 'UTC') {
  if (!isoTimestamp) {
    return '—';
  }
  const date = new Date(isoTimestamp);
  if (Number.isNaN(date.getTime())) {
    return String(isoTimestamp);
  }
  try {
    return new Intl.DateTimeFormat('en-US', {
      timeZone: timezone || 'UTC',
      month: 'short',
      day: 'numeric',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    }).format(date);
  } catch {
    return date.toISOString();
  }
}

export function formatPeriodLabel(point, groupBy) {
  if (!point) {
    return '';
  }
  if (groupBy === 'MONTH' && point.periodStart) {
    const [year, month] = String(point.periodStart).split('-');
    const date = new Date(Number(year), Number(month) - 1, 1);
    if (!Number.isNaN(date.getTime())) {
      return date.toLocaleDateString('en-US', { month: 'short', year: 'numeric' });
    }
  }
  if (groupBy === 'WEEK' && point.periodStart && point.periodEnd) {
    return `${formatShortDate(point.periodStart)} – ${formatShortDate(point.periodEnd)}`;
  }
  if (point.periodStart) {
    return formatShortDate(point.periodStart);
  }
  return point.periodKey || '';
}

function formatShortDate(isoDate) {
  const [year, month, day] = String(isoDate).split('-').map(Number);
  if (!year || !month || !day) {
    return String(isoDate);
  }
  const date = new Date(year, month - 1, day);
  return date.toLocaleDateString('en-US', { month: 'short', day: 'numeric' });
}

export function formatTransactionType(type) {
  if (!type) {
    return 'Transaction';
  }
  return String(type)
    .toLowerCase()
    .split('_')
    .map((word) => word.charAt(0).toUpperCase() + word.slice(1))
    .join(' ');
}
