import { useEffect, useState } from 'react';
import { Download, ExternalLink, FileSpreadsheet, FileText, RefreshCw } from 'lucide-react';
import { useSession } from '../auth/SessionContext.jsx';
import { fetchApiFile } from '../api/download.js';
import { Modal } from '../components/ui/Modal.jsx';
import { columnName, extractWorkbookXml, parseWorkbookPreview } from './workbookPreview.js';

export function FilePreviewDialog({ file, onClose }) {
  const { api } = useSession();
  const [revision, setRevision] = useState(0);
  const [state, setState] = useState({ loading: true, url: '', table: null, error: '' });
  const params = JSON.stringify(file.params || {});
  useEffect(() => {
    let live = true;
    let url = '';
    const controller = new AbortController();
    setState({ loading: true, url: '', table: null, error: '' });
    fetchApiFile(api, file.path, JSON.parse(params), controller.signal).then(async blob => {
      if (!(blob instanceof Blob) || !blob.size) throw new Error('File trả về không có nội dung.');
      let table = null;
      if (file.kind === 'xlsx') table = parseWorkbookPreview(extractWorkbookXml(new Uint8Array(await blob.arrayBuffer())));
      else if (!(await blob.slice(0, 5).text()).startsWith('%PDF-')) throw new Error('Nội dung trả về không phải PDF.');
      if (!live) return;
      url = URL.createObjectURL(blob);
      setState({ loading: false, url, table, error: '' });
    }).catch(error => { if (live) setState({ loading: false, url: '', table: null, error: error.message || 'Không đọc được file. Vui lòng thử lại.' }); });
    return () => { live = false; controller.abort(); if (url) URL.revokeObjectURL(url); };
  }, [api, file.kind, file.path, params, revision]);
  function download() {
    const link = document.createElement('a'); link.href = state.url; link.download = file.name.replace(/[^A-Za-z0-9._-]/g, '_'); document.body.appendChild(link); link.click(); link.remove();
  }
  return <Modal title={file.kind === 'xlsx' ? 'Xem trước file Excel' : 'Xem trước phiếu PDF'} description={file.title} onClose={onClose} className="file-preview-dialog">
    <div className="file-preview-toolbar"><span>{file.kind === 'xlsx' ? <FileSpreadsheet size={18} aria-hidden="true" /> : <FileText size={18} aria-hidden="true" />}{file.name}</span><div className="form-actions">{state.url && file.kind === 'pdf' && <a href={state.url} target="_blank" rel="noopener noreferrer" className="button button-secondary"><ExternalLink size={15} aria-hidden="true" />Mở PDF trong tab mới</a>}<button type="button" className="button button-primary" disabled={!state.url || state.loading} onClick={download}><Download size={15} aria-hidden="true" />Tải file đang xem</button></div></div>
    {state.loading ? <div className="loading-state" role="status">Đang tạo và tải bản xem trước…</div> : state.error ? <div className="empty-state"><p className="error-message" role="alert">{state.error}</p><button type="button" className="button button-secondary" onClick={() => setRevision(value => value + 1)}><RefreshCw size={15} aria-hidden="true" />Thử lại</button></div> : file.kind === 'pdf' ? <><iframe title="Nội dung phiếu PDF" className="pdf-preview" src={state.url} /><p className="form-hint">Nếu trình duyệt không hiển thị PDF, mở trong tab mới hoặc tải file. Có thể in bằng trình xem PDF.</p></> : <><p className="form-hint" role="status">Đang xem {state.table.rows.length} / {state.table.totalRows} dòng đầu của trang tính. File tải xuống chứa toàn bộ dữ liệu do Backend xuất.</p><div className="xlsx-preview" role="region" tabIndex={0} aria-label="Nội dung file Excel"><table><thead><tr><th scope="col">#</th>{Array.from({ length: state.table.columns }, (_, index) => <th scope="col" key={index}>{columnName(index)}</th>)}</tr></thead><tbody>{state.table.rows.map(row => <tr key={row.number}><th scope="row">{row.number}</th>{Array.from({ length: state.table.columns }, (_, index) => <td key={index} className={row.cells[index]?.heading ? 'xlsx-heading' : ''} style={{ backgroundColor: row.cells[index]?.background }}>{row.cells[index]?.text || ''}</td>)}</tr>)}</tbody></table></div></>}
  </Modal>;
}
