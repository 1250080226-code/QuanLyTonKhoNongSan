import { rowClick } from '../components/rowClick.js';
import { RecordCode } from '../components/RecordCode.jsx';
import { documentStatus } from './operations.js';

export function DocumentList({ rows, busy, onOpen }) {
  return <div className="readable-table-wrap" role="region" aria-label="Bảng chứng từ">
    <table className="data-table readable-table" aria-label="Danh sách chứng từ">
      <colgroup><col className="table-code-column" /><col /><col /><col /><col className="table-actions-column" /></colgroup>
      <thead><tr><th scope="col">Mã phiếu</th><th scope="col">Trạng thái</th><th scope="col">Người lập</th><th scope="col">Ngày tạo</th><th scope="col">Thao tác</th></tr></thead>
      <tbody>{rows.map(row => <tr key={row.id} {...rowClick(() => onOpen(row.id), busy)}>
        <td><RecordCode value={row.code} label="Mã phiếu" /></td>
        <td data-label="Trạng thái"><span className={`document-status ${row.isCancelled ? 'is-cancelled' : row.status}`}>{documentStatus(row)}</span></td>
        <td data-label="Người lập">{row.createdByName}</td>
        <td data-label="Ngày tạo"><time dateTime={row.createdAt}>{new Date(row.createdAt).toLocaleDateString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' })}</time><small>{new Date(row.createdAt).toLocaleTimeString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh', hour: '2-digit', minute: '2-digit' })}</small></td>
        <td className="table-actions" data-label="Thao tác"><button className="button button-quiet" disabled={busy} aria-label={`Xem ${row.code}`} onClick={() => onOpen(row.id)}>Xem chi tiết →</button></td>
      </tr>)}</tbody>
    </table>
  </div>;
}
