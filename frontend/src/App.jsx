import { lazy, Suspense } from 'react';
import { BrowserRouter, Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { SessionProvider, useSession } from './auth/SessionContext.jsx';
import { AppShell } from './components/AppShell.jsx';
import { LoginPage } from './pages/LoginPage.jsx';
import { WarehousesPage } from './pages/WarehousesPage.jsx';
import { AccountPage } from './pages/AccountPage.jsx';
import { CatalogPage } from './pages/CatalogPage.jsx';
import { catalogs } from './catalog/catalogs.js';
import { UsersPage } from './pages/UsersPage.jsx';
import { DocumentsPage } from './operations/DocumentsPage.jsx';
import { StockPage } from './operations/StockPage.jsx';
import { LotsPage } from './operations/LotsPage.jsx';
import { ReportsPage } from './reports/ReportsPage.jsx';
import { RequestsPage } from './requests/RequestsPage.jsx';
import { QualityPage } from './quality/QualityPage.jsx';
const DashboardPage = lazy(() => import('./reports/DashboardPage.jsx').then(module => ({ default: module.DashboardPage })));
const PublicCatalogPage = lazy(() => import('./public/PublicCatalogPage.jsx').then(module => ({ default: module.PublicCatalogPage })));

function ProtectedShell() {
  const { session } = useSession();
  const { pathname } = useLocation();
  return session ? <AppShell /> : <Navigate to={pathname === '/' ? '/san-pham' : '/login'} replace />;
}

export default function App() {
  // All navigation destinations are fixed internal paths. Do not pass an
  // untrusted returnUrl/query parameter into Link, Navigate or useNavigate.
  return <BrowserRouter><SessionProvider><Routes>
    <Route path="/login" element={<LoginPage />} />
    <Route path="/san-pham" element={<Suspense fallback={<p role="status">Đang tải danh mục…</p>}><PublicCatalogPage /></Suspense>} />
    <Route element={<ProtectedShell />}>
      <Route path="/" element={<WarehousesPage />} />
      <Route path="/nhap-kho" element={<DocumentsPage resource="receipts" />} />
      <Route path="/xuat-kho" element={<DocumentsPage key="issues" resource="issues" />} />
      <Route path="/kiem-ke" element={<DocumentsPage key="stock-counts" resource="stock-counts" />} />
      <Route path="/ton-kho" element={<StockPage />} />
      <Route path="/chat-luong-lo" element={<LotsPage />} />
      <Route path="/yeu-cau-xuat" element={<RequestsPage />} />
      <Route path="/kiem-tra-chat-luong" element={<QualityPage />} />
      <Route path="/bao-cao" element={<ReportsPage />} />
      <Route path="/tong-quan" element={<Suspense fallback={<section className="panel" aria-busy="true"><div className="panel-body" role="status">Đang tải tổng quan…</div></section>}><DashboardPage /></Suspense>} />
      {Object.entries(catalogs).map(([resource, config]) => <Route key={resource} path={config.path} element={<CatalogPage key={resource} resource={resource} />} />)}
      <Route path="/tai-khoan" element={<AccountPage />} />
      <Route path="/nguoi-dung" element={<UsersPage />} />
    </Route>
    <Route path="*" element={<Navigate to="/" replace />} />
  </Routes></SessionProvider></BrowserRouter>;
}
