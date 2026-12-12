import { useState } from 'react';
import { useSession } from '../auth/SessionContext.jsx';
import { apiMessage } from '../api/client.js';
import { roleNames } from '../components/Brand.jsx';

export function AccountPage() {
  const { api, session, clearSession } = useSession();
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const profile = session.profile;

  async function submit(event) {
    event.preventDefault();
    if (busy) return;
    setError('');
    if (newPassword !== confirmPassword) { setError('Hai lần nhập mật khẩu mới chưa khớp.'); return; }
    setBusy(true);
    try {
      await api.put('/auth/password', { currentPassword, newPassword });
      clearSession('Đã đổi mật khẩu. Vui lòng đăng nhập lại.');
    } catch (failure) { setError(apiMessage(failure)); }
    finally { setBusy(false); }
  }
  return <>
    <div className="page-heading"><div><span className="eyebrow">THIẾT LẬP CÁ NHÂN</span><h1 tabIndex={-1}>Tài khoản của bạn</h1><p className="muted">Thông tin truy cập và bảo mật tài khoản.</p></div></div>
    <div className="account-grid">
      <section className="panel profile-panel"><div className="panel-heading"><h2>Thông tin tài khoản</h2></div><dl className="profile-details">
        <div><dt>Họ và tên</dt><dd>{profile.displayName}</dd></div><div><dt>Tên đăng nhập</dt><dd>{profile.username}</dd></div>
        <div><dt>Vai trò</dt><dd>{profile.roleCodes.map((role) => roleNames[role] || role).join(', ')}</dd></div>
        <div><dt>Trạng thái</dt><dd><span className="status-pill"><span />Đang hoạt động</span></dd></div>
      </dl></section>
      <section className="panel password-panel"><div className="panel-heading"><h2>Đổi mật khẩu</h2></div><div className="panel-body">
        <p className="muted">Sau khi đổi mật khẩu, bạn cần đăng nhập lại trên các thiết bị đang sử dụng.</p>
        {error && <div className="error-message" role="alert">{error}</div>}
        <form onSubmit={submit} aria-busy={busy}>
          <div className="field"><label htmlFor="current-password">Mật khẩu hiện tại</label><input id="current-password" type="password" autoComplete="current-password" required maxLength={200} value={currentPassword} onChange={(e) => setCurrentPassword(e.target.value)} /></div>
          <div className="field"><label htmlFor="new-password">Mật khẩu mới</label><input id="new-password" type="password" autoComplete="new-password" required minLength={12} maxLength={72} aria-describedby="password-hint" value={newPassword} onChange={(e) => setNewPassword(e.target.value)} /><small id="password-hint">Sử dụng ít nhất 12 ký tự, kết hợp chữ, số và ký hiệu.</small></div>
          <div className="field"><label htmlFor="confirm-password">Nhập lại mật khẩu mới</label><input id="confirm-password" type="password" autoComplete="new-password" required minLength={12} maxLength={72} value={confirmPassword} onChange={(e) => setConfirmPassword(e.target.value)} /></div>
          <button className="button button-primary" disabled={busy} type="submit">{busy ? 'Đang cập nhật…' : 'Cập nhật mật khẩu'}</button>
        </form>
      </div></section>
    </div>
  </>;
}
