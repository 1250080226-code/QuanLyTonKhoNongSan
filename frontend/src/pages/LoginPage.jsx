import { useState } from 'react';
import { Link, Navigate } from 'react-router-dom';
import { useSession } from '../auth/SessionContext.jsx';
import { apiMessage } from '../api/client.js';
import { Brand } from '../components/Brand.jsx';
import { FormError } from '../components/FormError.jsx';

export function LoginPage() {
  const { session, notice, login } = useSession();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [visible, setVisible] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  if (session) return <Navigate to="/" replace />;

  async function submit(event) {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setError('');
    try { await login(username.trim(), password); }
    catch (failure) { setError(apiMessage(failure)); }
    finally { setBusy(false); }
  }

  return <div className="login-layout login-layout--cinematic">
    <aside className="login-story">
      <div className="login-landscape" aria-hidden="true"><img src="/images/harvest-dawn.png" width="1672" height="941" alt="" decoding="async" /></div>
      <Brand inverse />
      <div className="story-content">
        <span className="eyebrow story-eyebrow">TỪ MÙA VỤ ĐẾN TỪNG LÔ HÀNG</span>
        <h2>Giữ trọn giá trị.<br /><em>Quản lý rõ ràng.</em></h2>
        <p>Kết nối đội ngũ kho trong một không gian làm việc chung, với quyền truy cập rõ ràng.</p>
        <div className="login-scene-caption"><span>NÔNG SẢN / KHO VẬN</span><span>Hình ảnh minh họa</span></div>
      </div>
      <p className="story-footer">Được thiết kế cho công việc tại kho.</p>
    </aside>
    <main className="login-main">
      <div className="mobile-brand"><Brand /></div>
      <div className="login-form-wrap">
        <div className="small-tag"><span /> Hệ thống quản lý kho</div>
        <h1>Chào mừng trở lại</h1>
        <p className="muted login-description">Đăng nhập để truy cập không gian làm việc của bạn.</p>
        {notice && <div className="notice" role="status">{notice}</div>}
        <FormError message={error} />
        <form onSubmit={submit} aria-busy={busy}>
          <div className="field">
            <label htmlFor="username">Tên đăng nhập</label>
            <input id="username" name="username" autoComplete="username" required maxLength={100}
              value={username} onChange={(event) => setUsername(event.target.value)} placeholder="Nhập tên đăng nhập" />
          </div>
          <div className="field">
            <label htmlFor="password">Mật khẩu</label>
            <div className="password-field">
              <input id="password" name="password" type={visible ? 'text' : 'password'} autoComplete="current-password"
                required maxLength={200} value={password} onChange={(event) => setPassword(event.target.value)} placeholder="Nhập mật khẩu" />
              <button type="button" className="password-toggle" aria-label={visible ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
                aria-pressed={visible} onClick={() => setVisible(!visible)}>{visible ? 'Ẩn' : 'Hiện'}</button>
            </div>
          </div>
          <button className="button button-primary login-submit" disabled={busy} type="submit">
            {busy ? 'Đang đăng nhập…' : 'Đăng nhập'}<span aria-hidden="true">↗</span>
          </button>
        </form>
        <p className="login-help">Chưa có tài khoản? Liên hệ quản trị viên để được cấp quyền truy cập.</p>
        <p className="login-help"><Link to="/san-pham">Khách / Đối tác: Xem danh mục nông sản →</Link></p>
      </div>
      <footer className="login-footer"><span>Nông Sản</span><span>Quản lý kho · Làm việc tập trung</span></footer>
    </main>
  </div>;
}
