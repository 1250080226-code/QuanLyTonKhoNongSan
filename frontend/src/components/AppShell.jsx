import { useEffect, useState } from 'react';
import { NavLink, Outlet, useLocation } from 'react-router-dom';
import { ArrowDownToLine, ArrowUpFromLine, Boxes, ChartNoAxesCombined, ChevronRight, ClipboardCheck, ClipboardList, Layers, Microscope, LayoutDashboard, Leaf, LogOut, MapPinned, Menu, PanelLeftClose, PanelLeftOpen, Scale, Search, ShieldCheck, Truck, UserRound, Users, UsersRound, Warehouse } from 'lucide-react';
import { useSession } from '../auth/SessionContext.jsx';
import { apiMessage } from '../api/client.js';
import { Brand } from './Brand.jsx';
import { navigationFor } from './navigation.js';
import { QuickSearch } from './QuickSearch.jsx';
import { ExpiryNotifications } from './ExpiryNotifications.jsx';
import { Modal } from './ui/Modal.jsx';
import { WarehouseScopeProvider } from './WarehouseScope.jsx';
import { RoleBadge } from './RoleBadge.jsx';
import { ApiAlerts } from './ApiAlerts.jsx';

const icons = { dashboard: LayoutDashboard, warehouse: Warehouse, receipt: ArrowDownToLine, issue: ArrowUpFromLine, count: ClipboardCheck, request: ClipboardList, inspection: Microscope, stock: Boxes, quality: ShieldCheck, report: ChartNoAxesCombined, product: Leaf, category: Layers, unit: Scale, supplier: Truck, customer: UsersRound, location: MapPinned, users: Users, account: UserRound };

function Navigation({ profile, onNavigate }) {
  const items = navigationFor(profile);
  return <nav aria-label="Điều hướng chính">{items.map((item, index) => {
    const Icon = icons[item.icon];
    return <div key={item.path}>
      {item.group !== items[index - 1]?.group && <p className="nav-label">{item.group}</p>}
      <NavLink to={item.path} end title={item.label} aria-label={item.label} onClick={onNavigate}>
        <Icon size={18} strokeWidth={1.7} aria-hidden="true" /><span className="nav-text">{item.label}</span>
      </NavLink>
    </div>;
  })}</nav>;
}

export function AppShell() {
  return <WarehouseScopeProvider><ShellFrame /></WarehouseScopeProvider>;
}

function ShellFrame() {
  const { session, logout } = useSession();
  const { pathname } = useLocation();
  const [collapsed, setCollapsed] = useState(() => { try { return localStorage.getItem('nongsan.sidebar.collapsed') === 'true'; } catch { return false; } });
  const [mobile, setMobile] = useState(false);
  const [search, setSearch] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const profile = session.profile;
  const current = navigationFor(profile).find(row => row.path === pathname)?.label || 'Không gian làm việc';
  useEffect(() => { try { localStorage.setItem('nongsan.sidebar.collapsed', String(collapsed)); } catch { /* Preferences remain usable in memory. */ } }, [collapsed]);
  useEffect(() => {
    setMobile(false); setSearch(false);
    const focusHeading = () => { const heading = document.querySelector('main h1'); if (heading) { heading.focus(); return true; } return false; };
    if (focusHeading()) return;
    const observer = new MutationObserver(() => { if (focusHeading()) observer.disconnect(); });
    observer.observe(document.getElementById('main-content'), { childList: true, subtree: true });
    return () => observer.disconnect();
  }, [pathname]);
  useEffect(() => {
    const shortcut = event => { if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k' && !document.querySelector('dialog[open]')) { event.preventDefault(); setSearch(true); } };
    document.addEventListener('keydown', shortcut);
    return () => document.removeEventListener('keydown', shortcut);
  }, []);
  async function signOut() {
    setBusy(true); setError('');
    try { await logout(); } catch (failure) { setError(apiMessage(failure)); } finally { setBusy(false); }
  }
  return <div className={'app-layout inventory-app' + (collapsed ? ' is-collapsed' : '')}>
    <a className="skip-link" href="#main-content">Đến nội dung chính</a>
    <aside className="sidebar" aria-label="Thanh điều hướng">
      <div className="sidebar-brand"><Brand /><button type="button" className="icon-button collapse-button" aria-label={collapsed ? 'Mở rộng thanh điều hướng' : 'Thu gọn thanh điều hướng'} aria-expanded={!collapsed} onClick={() => setCollapsed(value => !value)}>{collapsed ? <PanelLeftOpen size={18} /> : <PanelLeftClose size={18} />}</button></div>
      <Navigation profile={profile} />
      <div className="sidebar-note"><span className="status-dot" /><span className="nav-text">Nông sản tươi.<br />Quản lý rõ ràng.</span></div>
    </aside>
    <div className="workspace">
      <header className="workspace-header">
        <div className="header-location"><button type="button" className="icon-button mobile-menu-trigger" aria-label="Mở menu điều hướng" aria-haspopup="dialog" onClick={() => setMobile(true)}><Menu size={21} /></button><span className="workspace-label">Nông Sản</span><ChevronRight size={13} aria-hidden="true" className="header-chevron" /><span className="header-current">{current}</span></div>
        <div className="header-tools">
          <button type="button" className="quick-search-trigger" aria-label="Mở tìm nhanh" aria-haspopup="dialog" onClick={() => setSearch(true)}><Search size={16} aria-hidden="true" /><span>Tìm nhanh…</span><kbd>Ctrl K</kbd></button>
          <ExpiryNotifications />
          <div className="user-menu"><div className="avatar" aria-hidden="true">{profile.displayName.trim().split(/\s+/).slice(-2).map(word => word[0]).join('')}</div><div className="user-identity"><strong>{profile.displayName}</strong><RoleBadge roleCodes={profile.roleCodes} /></div><button type="button" className="icon-button" aria-label={busy ? 'Đang đăng xuất' : 'Đăng xuất'} disabled={busy} onClick={signOut}><LogOut size={17} aria-hidden="true" /></button></div>
        </div>
      </header>
      {error && <div className="shell-error error-message" role="alert">{error}</div>}
      <ApiAlerts />
      <main id="main-content" className="workspace-main"><Outlet /></main>
      <footer className="workspace-footer">Nông Sản <span>Không gian quản lý kho nội bộ</span></footer>
    </div>
    {mobile && <Modal title="Điều hướng" onClose={() => setMobile(false)} className="mobile-navigation"><Brand /><Navigation profile={profile} onNavigate={() => setMobile(false)} /></Modal>}
    {search && <QuickSearch onClose={() => setSearch(false)} />}
  </div>;
}
