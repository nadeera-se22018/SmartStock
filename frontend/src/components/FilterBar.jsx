import React from 'react';
import { GRANULARITY_OPTIONS, getTimezoneOptions } from '../utils/formatters';

const DATE_PRESETS = [
  { key: '7d', label: '7D' },
  { key: '30d', label: '30D' },
  { key: '90d', label: '90D' },
  { key: 'mtd', label: 'MTD' },
];

export function FilterBar({
  filters,
  activePreset,
  isLoading,
  validationError,
  onDateChange,
  onPresetSelect,
  onTimezoneChange,
  onGroupByChange,
  onRecentLimitChange,
  onRefresh,
}) {
  const timezones = getTimezoneOptions(filters.timezone);

  return (
    <section className="filter-bar" aria-label="Dashboard filters">
      <div className="filter-bar__row">
        <div className="filter-group">
          <span className="field-label">Quick Range</span>
          <div className="segmented-control" role="group" aria-label="Date range presets">
            {DATE_PRESETS.map((preset) => (
              <button
                key={preset.key}
                type="button"
                className={`segmented-control__btn ${activePreset === preset.key ? 'is-active' : ''}`}
                onClick={() => onPresetSelect(preset.key)}
              >
                {preset.label}
              </button>
            ))}
          </div>
        </div>

        <div className="filter-group">
          <label htmlFor="filter-from" className="field-label">From</label>
          <input
            id="filter-from"
            type="date"
            className="input-control"
            value={filters.from}
            max={filters.to || undefined}
            onChange={(event) => onDateChange('from', event.target.value)}
          />
        </div>

        <div className="filter-group">
          <label htmlFor="filter-to" className="field-label">To</label>
          <input
            id="filter-to"
            type="date"
            className="input-control"
            value={filters.to}
            min={filters.from || undefined}
            onChange={(event) => onDateChange('to', event.target.value)}
          />
        </div>

        <div className="filter-group">
          <label htmlFor="filter-timezone" className="field-label">Timezone</label>
          <select
            id="filter-timezone"
            className="input-control"
            value={filters.timezone}
            onChange={(event) => onTimezoneChange(event.target.value)}
          >
            {timezones.map((tz) => (
              <option key={tz} value={tz}>
                {tz}
              </option>
            ))}
          </select>
        </div>

        <div className="filter-group">
          <span className="field-label">Granularity</span>
          <div className="segmented-control" role="group" aria-label="Trend granularity">
            {GRANULARITY_OPTIONS.map((option) => (
              <button
                key={option.value}
                type="button"
                className={`segmented-control__btn ${filters.groupBy === option.value ? 'is-active' : ''}`}
                aria-pressed={filters.groupBy === option.value}
                onClick={() => onGroupByChange(option.value)}
              >
                {option.label}
              </button>
            ))}
          </div>
        </div>

        <div className="filter-group filter-group--compact">
          <label htmlFor="filter-recent-limit" className="field-label">Recent Feed</label>
          <select
            id="filter-recent-limit"
            className="input-control"
            value={filters.recentLimit}
            onChange={(event) => onRecentLimitChange(Number(event.target.value))}
          >
            <option value={5}>5 items</option>
            <option value={10}>10 items</option>
            <option value={20}>20 items</option>
          </select>
        </div>

        <div className="filter-group filter-group--action">
          <button
            type="button"
            className="btn btn--primary"
            onClick={onRefresh}
            disabled={isLoading || Boolean(validationError)}
          >
            {isLoading ? 'Refreshing…' : 'Refresh'}
          </button>
        </div>
      </div>

      {validationError && (
        <p className="filter-bar__error" role="alert">
          {validationError}
        </p>
      )}
    </section>
  );
}
