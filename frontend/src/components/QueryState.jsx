export function QueryState({ query, children }) {
  if (query.loading) return <div className="loading-state" role="status">Đang tải dữ liệu…</div>;
  if (query.error) return <div className="empty-state"><p role="alert" className="error-message">{query.error}</p><button type="button" className="button button-secondary" onClick={query.refresh}>Thử lại</button></div>;
  return children;
}

export function Pagination({ data, page, onChange, loading }) {
  if (!data) return null;
  return <div className="pagination"><span>{data.totalElements} dòng</span><div className="pagination-buttons"><button type="button" className="button button-secondary" disabled={!page || loading} onClick={() => onChange(page - 1)}>Trang trước</button><span>{page + 1} / {Math.max(1, data.totalPages)}</span><button type="button" className="button button-secondary" disabled={page + 1 >= data.totalPages || loading} onClick={() => onChange(page + 1)}>Trang sau</button></div></div>;
}
