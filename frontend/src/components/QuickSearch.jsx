import { useEffect, useState } from 'react';
import { ArrowUpRight, Search } from 'lucide-react';
import { Link } from 'react-router-dom';
import { useSession } from '../auth/SessionContext.jsx';
import { apiMessage } from '../api/client.js';
import { findNavigation } from './navigation.js';
import { Modal } from './ui/Modal.jsx';

export function QuickSearch({ onClose }) {
  const { api, session } = useSession();
  const [text, setText] = useState('');
  const [state, setState] = useState({ rows: [], loading: false, error: '' });
  useEffect(() => {
    const query = text.trim();
    if (query.length < 2) { setState({ rows: [], loading: false, error: '' }); return; }
    let live = true;
    const controller = new AbortController();
    setState({ rows: [], loading: true, error: '' });
    const timer = setTimeout(() => api.get('/products', { params: { search: query, size: 6 }, signal: controller.signal })
      .then(({ data }) => { if (live) setState({ rows: data.content, loading: false, error: '' }); })
      .catch(error => { if (live) setState({ rows: [], loading: false, error: apiMessage(error) }); }), 250);
    return () => { live = false; clearTimeout(timer); controller.abort(); };
  }, [api, text]);
  const routes = findNavigation(session.profile, text);
  function closeOnEscape(event) {
    if (event.key !== 'Escape') return;
    // Search inputs can consume Escape to clear their text before a dialog sees it.
    event.preventDefault();
    event.stopPropagation();
    onClose();
  }
  return <Modal title="Tìm nhanh" description="Đi tới chức năng hoặc tìm nông sản theo mã và tên." onClose={onClose} className="search-dialog">
    <label className="search-input"><Search size={19} aria-hidden="true" /><input data-autofocus type="search" maxLength={200} value={text} onChange={event => setText(event.target.value)} onKeyDown={closeOnEscape} aria-label="Tìm chức năng hoặc nông sản" placeholder="Ví dụ: nhập kho, xoài, DEMO_SP…" /></label>
    <h3 className="section-label">CHỨC NĂNG</h3><ul className="search-results">{routes.map(row => <li key={row.path}><Link to={row.path} onClick={onClose}><span>{row.label}</span><ArrowUpRight size={15} aria-hidden="true" /></Link></li>)}</ul>
    {!routes.length && <p className="form-hint">Không tìm thấy chức năng phù hợp.</p>}
    {text.trim().length >= 2 && <><h3 className="section-label">NÔNG SẢN</h3><p role="status" className="form-hint">{state.loading ? 'Đang tìm nông sản…' : !state.rows.length && !state.error ? 'Không có nông sản phù hợp.' : `${state.rows.length} kết quả hiển thị`}</p>{state.error && <p role="alert" className="error-message">{state.error}</p>}<ul className="search-results">{state.rows.map(row => <li key={row.id}><Link to={`/nong-san?search=${encodeURIComponent(row.code)}`} onClick={onClose}><span><strong>{row.name}</strong><small>{row.code}</small></span><ArrowUpRight size={15} aria-hidden="true" /></Link></li>)}</ul></>}
  </Modal>;
}
