import { useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { ArrowRight, ChevronLeft, ChevronRight, Leaf, LogIn, Mail, MapPin, Phone, Search } from 'lucide-react';
import { publicFilters } from './catalog.js';
import { usePublicCategories, usePublicQuery } from './usePublicCatalog.js';
import { PublicProductCard, PublicProductDetail } from './PublicProduct.jsx';
import { HarvestExperience } from './HarvestExperience.jsx';
import { useMotionAllowed, useReveal } from './useReveal.js';
import './public-catalog.css';
import { useVietnamMonth } from '../catalog/useVietnamMonth.js';

function PublicContact() {
  const query = usePublicQuery('/contact');
  return <section id="lien-he" className="public-contact" aria-labelledby="public-contact-title" data-reveal>
    <div className="public-contact-intro"><p className="public-eyebrow">03 / KẾT NỐI VỚI CHÚNG TÔI</p><h2 id="public-contact-title" tabIndex={-1}>Thông tin liên hệ</h2><p>Trao đổi về nông sản, quy cách đóng gói và yêu cầu chất lượng trước khi giao nhận.</p><a href="#danh-muc" className="public-contact-catalog">Khám phá danh mục<ArrowRight size={18} aria-hidden="true" /></a></div>
    {query.loading ? <p className="public-contact-state" role="status">Đang tải liên hệ…</p> : query.error ? <div className="public-contact-state" role="alert"><p>{query.error}</p><button className="button button-secondary" onClick={query.refresh}>Tải lại liên hệ</button></div>
      : <address><p className="public-contact-organization">ĐƠN VỊ LIÊN HỆ<strong>{query.data.organization || 'Nông Sản'}</strong></p><dl className="public-contact-channels"><div><dt><Phone size={18} aria-hidden="true" />Điện thoại</dt><dd>{query.data.phone || 'Chưa cập nhật'}</dd></div><div><dt><Mail size={18} aria-hidden="true" />Email</dt><dd>{query.data.email || 'Chưa cập nhật'}</dd></div><div><dt><MapPin size={18} aria-hidden="true" />Địa chỉ</dt><dd>{query.data.address || 'Chưa cập nhật'}</dd></div></dl></address>}
  </section>;
}

export function PublicCatalogPage() {
  const calendar = useVietnamMonth();
  const [params, setParams] = useSearchParams();
  const selected = params.get('product');
  const contactRequested = useRef(false);
  const filters = publicFilters(params);
  const [text, setText] = useState(filters.search);
  const [category, setCategory] = useState(filters.categoryId);
  const categories = usePublicCategories();
  const query = usePublicQuery('/products', filters);
  const results = useRef(null);
  const focusResults = useRef(false);
  useEffect(() => { setText(filters.search); setCategory(filters.categoryId); }, [filters.search, filters.categoryId]);
  useEffect(() => { if (!query.loading && focusResults.current) { results.current?.focus(); focusResults.current = false; } }, [query.loading]);
  useEffect(() => {
    if (selected || !contactRequested.current) return;
    // Move focus after Modal's cleanup has restored the previous product link.
    contactRequested.current = false;
    document.getElementById('public-contact-title')?.focus();
    document.getElementById('lien-he')?.scrollIntoView();
  }, [selected]);
  function update(next) {
    focusResults.current = true;
    const value = new URLSearchParams();
    if (next.search) value.set('search', next.search);
    if (next.categoryId) value.set('category', next.categoryId);
    if (next.page) value.set('page', String(next.page));
    setParams(value);
  }
  function productLink(id) {
    const value = new URLSearchParams(params);
    value.set('product', id);
    return `/san-pham?${value.toString()}`;
  }
  function closeDetail() {
    const value = new URLSearchParams(params);
    value.delete('product');
    setParams(value, { replace: true });
  }
  const rows = query.data?.content || [];
  const motion = useMotionAllowed();
  const page = useRef(null);
  // Quét lại khi tải xong / đổi bộ lọc / đổi trang để thẻ mới cũng hiện dần.
  useReveal(page, motion, [query.loading, query.error, rows.length, filters.search, filters.categoryId, filters.page]);
  return <div ref={page} className={'public-catalog public-catalog--cinematic' + (motion ? ' public-motion' : '')}>
    <a className="public-skip" href="#danh-muc">Đi đến danh mục</a>
    <header className="public-header"><div className="public-header-inner">
      <Link to="/san-pham" className="public-brand" aria-label="Nông Sản · Danh mục công khai"><span><Leaf size={23} aria-hidden="true" /></span><div><strong>Nông Sản</strong><small>DANH MỤC SẢN PHẨM</small></div></Link>
      <nav aria-label="Điều hướng công khai"><a href="#hanh-trinh" className="public-journey-link">Hành trình</a><a href="#danh-muc" className="public-catalog-link">Nông sản</a><a href="#lien-he">Liên hệ</a><Link to="/login" className="public-login" aria-label="Đăng nhập nội bộ"><LogIn size={16} aria-hidden="true" /><span className="public-login-full">Đăng nhập nội bộ</span><span className="public-login-short">Nội bộ</span></Link></nav>
    </div></header>
    <main>
      <HarvestExperience />
      <div className="public-container">
      <section id="danh-muc" className="public-listing" aria-labelledby="public-results-title">
        <div className="public-list-heading" data-reveal><div><p className="harvest-kicker">02 / DANH MỤC CÔNG KHAI</p><h2 id="public-results-title" ref={results} tabIndex={-1}>Nông sản cho từng nhu cầu.</h2></div><span role="status">{query.loading ? 'Đang cập nhật…' : query.error ? 'Chưa tải được dữ liệu' : `${query.data?.totalElements || 0} sản phẩm`}</span></div>
        <p className="public-season-context" data-reveal>Mùa vụ tháng {calendar.month}/{calendar.year} · Tự cập nhật theo giờ Việt Nam từ lịch của từng sản phẩm.</p>
        <form className="public-filters" data-reveal onSubmit={event => { event.preventDefault(); update({ search: text.trim(), categoryId: category, page: 0 }); }}>
          <div className="public-search"><label htmlFor="public-search">Tìm sản phẩm</label><div><Search size={18} aria-hidden="true" /><input id="public-search" type="search" maxLength={200} placeholder="Tên hoặc mã nông sản…" value={text} onChange={event => setText(event.target.value)} /></div></div>
          <div><label htmlFor="public-category">Nhóm nông sản</label><select id="public-category" disabled={categories.loading} value={category} onChange={event => setCategory(event.target.value)}><option value="">Tất cả nhóm</option>{category && !categories.rows.some(row => row.id === category) && <option value={category}>Nhóm đang chọn</option>}{categories.rows.map(row => <option key={row.id} value={row.id}>{row.name}</option>)}</select></div>
          <button className="button button-primary" type="submit">Tìm kiếm<ArrowRight size={16} aria-hidden="true" /></button>
        </form>
        {categories.error && <p role="alert" className="public-inline-error">Chưa tải được bộ lọc nhóm. <button type="button" onClick={categories.refresh}>Thử lại</button></p>}
        <div aria-busy={query.loading}>
          {query.loading ? <div className="public-product-grid" role="status" aria-label="Đang tải sản phẩm">{Array.from({ length: 6 }, (_,i) => <div key={i} className="public-skeleton"><div /><span /><span /></div>)}</div>
            : query.error ? <div className="public-empty" role="alert"><h3>Chưa tải được danh mục</h3><p>{query.error}</p><button className="button button-secondary" onClick={query.refresh}>Thử lại</button></div>
            : !rows.length ? <div className="public-empty" role="status"><Leaf size={34} aria-hidden="true" /><h3>{filters.search || filters.categoryId || filters.page ? 'Không có sản phẩm phù hợp' : 'Danh mục đang được cập nhật'}</h3><p>{filters.search || filters.categoryId || filters.page ? 'Thử từ khóa khác hoặc xem toàn bộ danh mục.' : 'Vui lòng quay lại sau hoặc xem thông tin liên hệ bên dưới.'}</p>{(filters.search || filters.categoryId || filters.page > 0) && <button className="button button-secondary" onClick={() => update({ search: '', categoryId: '', page: 0 })}>Xem tất cả</button>}</div>
            : <><div className="public-product-grid" key={`${filters.search}|${filters.categoryId}|${filters.page}`}>{rows.map((product, index) => <PublicProductCard key={product.id} index={index} product={product} href={productLink(product.id)} calendar={calendar} />)}</div><div className="public-pagination" data-reveal><span>Trang {filters.page + 1} / {Math.max(1,query.data.totalPages)}</span><div><button className="button button-secondary" disabled={filters.page === 0} onClick={() => update({ ...filters, page: filters.page - 1 })}><ChevronLeft size={16} aria-hidden="true" />Trước</button><button className="button button-secondary" disabled={filters.page + 1 >= query.data.totalPages} onClick={() => update({ ...filters, page: filters.page + 1 })}>Sau<ChevronRight size={16} aria-hidden="true" /></button></div></div></>}
        </div>
      </section>
      <PublicContact />
      </div>
    </main>
    <footer className="public-footer"><span>Nông Sản · Danh mục dành cho Khách / Đối tác</span><Link to="/login">Không gian làm việc nội bộ<ArrowRight size={14} aria-hidden="true" /></Link></footer>
    {selected && <PublicProductDetail key={selected} id={selected} onClose={closeDetail} calendar={calendar} onContact={() => { contactRequested.current = true; closeDetail(); }} />}
  </div>;
}

