import { useEffect, useState } from 'react';
import { useSession } from '../auth/SessionContext.jsx';
import { apiMessage } from '../api/client.js';
import { QualityBadge, blockedReason } from '../components/QualityBadge.jsx';
import { useStockOptions } from './useStockOptions.js';
import { WarehouseFilter, ProductLabel, CatalogSelect } from './StockFields.jsx';
import { RecordCode } from '../components/RecordCode.jsx';
import { formatDecimal, formatTime } from '../reports/reports.js';

function StockTable({ rows, mode }) {
  const balances = mode === 'balances';
  const prices = rows.some(row => row.unitCost !== undefined);
  return <div className="readable-table-wrap" role="region" aria-label="Bảng tồn kho và lịch sử"><table className="data-table readable-table" aria-label={balances ? 'Số dư theo lô' : 'Biến động kho'}>
    <colgroup><col className="table-product-column" /><col className="table-lot-column" /><col className="table-quantity-column" /><col className="table-condition-column" />{(!balances || prices) && <col className="table-value-column" />}</colgroup>
    <thead><tr><th scope="col">Nông sản</th><th scope="col">Lô / vị trí</th>{balances ? <><th scope="col" className="table-number">Tồn / có thể xuất</th><th scope="col">Hạn / chất lượng</th>{prices && <th scope="col" className="table-number">Giá trị / đơn giá</th>}</> : <><th scope="col" className="table-number">Biến động</th><th scope="col">Chứng từ</th><th scope="col">Thời điểm / người ghi</th></>}</tr></thead>
    <tbody>{rows.map(row => <tr key={row.id || `${row.lotId}:${row.locationId}`}>
      <td><ProductLabel product={row.product} /></td>
      <td data-label="Lô / vị trí"><RecordCode value={row.batchCode} /><small>{row.locationCode}</small></td>
      {balances ? <>
        <td data-label="Tồn / có thể xuất" className="table-number"><strong>{formatDecimal(row.quantityOnHand)} {row.product.unitCode}</strong><small>Xuất được: {formatDecimal(row.eligibleQuantity)}{Number(row.eligibleQuantity) === 0 && Number(row.quantityOnHand) > 0 && blockedReason(row) && ` (${blockedReason(row)})`}</small></td>
        <td data-label="Hạn / chất lượng"><div className="table-cell-stack"><time dateTime={row.expiryDate}>{row.expiryDate}</time><QualityBadge status={row.qualityStatus} expiryDate={row.expiryDate} /></div></td>
        {prices && <td data-label="Giá trị / đơn giá" className="table-number"><strong>{formatDecimal(row.value)} ₫</strong><small>Giá: {formatDecimal(row.unitCost)} ₫/{row.product.unitCode}</small></td>}
      </> : <>
        <td data-label="Biến động" className="table-number">{formatDecimal(row.quantityDelta)} {row.product.unitCode}</td>
        <td data-label="Chứng từ"><RecordCode value={row.sourceCode} label="Mã phiếu" /><small>{({ RECEIPT: 'Nhập kho', ISSUE: 'Xuất kho', STOCK_COUNT: 'Kiểm kê' })[row.type]}</small></td>
        <td data-label="Thời điểm / người ghi">{formatTime(row.occurredAt)}<small>{row.createdByName}</small></td>
      </>}
    </tr>)}</tbody>
  </table></div>;
}

export function StockPage() {
  const { api } = useSession();
  const stock = useStockOptions();
  const [mode, setMode] = useState('balances');
  const [productId, setProductId] = useState('');
  const [page, setPage] = useState(0);
  const [reload, setReload] = useState(0);
  const [state, setState] = useState({ loading: false, data: null, error: '' });
  useEffect(() => { setPage(0); }, [stock.warehouseId, productId, mode]);
  useEffect(() => {
    if (!stock.warehouseId) return;
    let live = true; const controller = new AbortController();
    setState(current => ({ ...current, loading: true, error: '' }));
    api.get(`/inventory/${mode}`, { params: { warehouseId: stock.warehouseId, page, size: 20, ...(mode === 'balances' && productId && { productId }) }, signal: controller.signal })
      .then(({ data }) => { if (live) setState({ data, loading: false, error: '' }); })
      .catch(failure => { if (live) setState({ data: null, loading: false, error: apiMessage(failure) }); });
    return () => { live = false; controller.abort(); };
  }, [api, stock.warehouseId, productId, page, mode, reload]);
  const rows = state.data?.content || [];
  return <>
    <div className="page-heading"><div><span className="eyebrow">NGHIỆP VỤ KHO</span><h1 tabIndex={-1}>Tồn kho</h1><p className="muted">Số dư theo lô/vị trí và lịch sử từ chứng từ đã ghi sổ.</p></div><button className="button button-secondary" disabled={state.loading} onClick={() => setReload(value => value + 1)}>Làm mới</button></div>
    <WarehouseFilter stock={stock} />
    <div className="operation-tabs" role="group" aria-label="Chế độ tra cứu"><button className={`button ${mode === 'balances' ? 'button-primary' : 'button-secondary'}`} aria-pressed={mode === 'balances'} onClick={() => setMode('balances')}>Số dư tồn</button><button className={`button ${mode === 'movements' ? 'button-primary' : 'button-secondary'}`} aria-pressed={mode === 'movements'} onClick={() => setMode('movements')}>Lịch sử biến động</button></div>
    {mode === 'balances' && <CatalogSelect id="stock-product" label="Nông sản" optional value={productId} rows={stock.options.products} onChange={setProductId} />}
    <section className="panel stock-results" aria-label="Kết quả tra cứu kho" aria-busy={state.loading}>{state.loading ? <div role="status" className="loading-state">Đang tải tồn kho…</div> : state.error ? <div className="empty-state"><p role="alert" className="error-message">{state.error}</p><button className="button button-secondary" onClick={() => setReload(value => value + 1)}>Thử lại</button></div> : !rows.length ? <div className="empty-state"><h2>Chưa có dữ liệu tồn kho</h2><p>Tồn và lịch sử xuất hiện sau khi phiếu được ghi sổ.</p></div> : <StockTable rows={rows} mode={mode} />}
      {state.data && <div className="pagination"><span>{state.data.totalElements} dòng</span><div className="pagination-buttons"><button className="button button-secondary" disabled={page === 0 || state.loading} onClick={() => setPage(value => value - 1)}>Trang trước</button><span>{page + 1} / {Math.max(1, state.data.totalPages)}</span><button className="button button-secondary" disabled={page + 1 >= state.data.totalPages || state.loading} onClick={() => setPage(value => value + 1)}>Trang sau</button></div></div>}
    </section>
  </>;
}
