import { ChevronDown, SlidersHorizontal } from 'lucide-react';

export function FilterPanel({ title, description, activeCount = 0, children }) {
  return <details className="filter-panel">
    <summary><SlidersHorizontal size={17} aria-hidden="true" /><span className="filter-panel-title">{title}<small>{description}</small></span>{activeCount > 0 && <span className="filter-panel-count">{activeCount} điều kiện</span>}<ChevronDown size={16} className="filter-panel-chevron" aria-hidden="true" /></summary>
    <div className="filter-panel-content">{children}</div>
  </details>;
}
