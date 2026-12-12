export function Brand({ inverse = false }) {
  return <div className={`brand ${inverse ? 'brand-inverse' : ''}`}>
    <span className="brand-mark" aria-hidden="true">
      <svg viewBox="0 0 32 32" fill="none"><path d="M8 23c0-10 5-15 17-16 0 12-5 18-14 18" stroke="currentColor" strokeWidth="2" strokeLinejoin="round"/><path d="m7 26 13-13M13 20v-6M17 16h6" stroke="currentColor" strokeWidth="2" strokeLinecap="round"/></svg>
    </span>
    <span><strong>Nông Sản</strong><span className="brand-caption">QUẢN LÝ KHO</span></span>
  </div>;
}

export const roleNames = {
  ROLE_ADMIN: 'Quản trị viên',
  ROLE_WAREHOUSE_MANAGER: 'Quản lý kho',
  ROLE_STAFF: 'Nhân viên kho',
};
