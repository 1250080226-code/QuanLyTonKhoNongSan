import { AlertTriangle, X } from 'lucide-react';
import { useSession } from '../auth/SessionContext.jsx';

const titles = { 403: 'Không đủ quyền truy cập', 409: 'Dữ liệu cần đối chiếu', 503: 'Hệ thống đang bận' };

export function ApiAlerts() {
  const { alerts, dismissAlert } = useSession();
  if (!alerts.length) return null;
  return <aside className="api-alerts" aria-label="Thông báo hệ thống">{alerts.map(row => <div className="api-alert" role="alert" key={row.id}>
    <AlertTriangle size={19} aria-hidden="true" /><div><strong>{titles[row.status]}</strong><p>{row.message}</p></div>
    <button type="button" className="icon-button" aria-label="Đóng thông báo hệ thống" onClick={() => dismissAlert(row.id)}><X size={16} aria-hidden="true" /></button>
  </div>)}</aside>;
}
