import { useState } from 'react';
import { ArrowUpRight, Leaf, Package, ShieldCheck } from 'lucide-react';
import { Link } from 'react-router-dom';
import { Modal } from '../components/ui/Modal.jsx';
import { publicApi, usePublicQuery } from './usePublicCatalog.js';
import { publicImagePath } from './catalog.js';
import { ProductSeason } from '../catalog/ProductSeason.jsx';

export function PublicPhoto({ product }) {
  const [failed, setFailed] = useState(false);
  return <div className="public-photo">{product.hasImage && !failed
    ? <img src={publicApi.getUri({ url: publicImagePath(product) })} alt={product.name} loading="lazy" onError={() => setFailed(true)} />
    : <span role="img" aria-label="Chưa có ảnh sản phẩm"><Leaf size={48} strokeWidth={1.1} aria-hidden="true" /></span>}</div>;
}

export function PublicProductCard({ product, href, calendar, index = 0 }) {
  // data-reveal: hiện dần khi cuộn tới; --reveal-index: so le theo vị trí trong hàng (tối đa 3 cột).
  return <article className="public-product-card" data-reveal style={{ '--reveal-index': index % 3 }}>
    <Link className="public-product-card-link" to={href} aria-label={`Xem chi tiết ${product.name}`}>
    <PublicPhoto key={`${product.id}:${product.imageVersion}`} product={product} />
    <div className="public-card-content">
      <p className="public-category">{product.categoryName} <span>· {product.unitCode}</span></p>
      <h3 className="public-card-title">{product.name}<ArrowUpRight size={18} aria-hidden="true" /></h3>
      <p className="public-product-code">{product.code}</p>
      <ProductSeason product={product} calendar={calendar} />
      <p className="public-product-description">{product.publicDescription || 'Xem quy cách đóng gói và thông tin chất lượng sản phẩm.'}</p>
      <div className="public-packaging"><Package size={16} aria-hidden="true" /><span>{product.packagingSpecification || 'Quy cách đang cập nhật'}</span></div>
    </div>
    </Link>
  </article>;
}

export function PublicProductDetail({ id, onClose, onContact, calendar }) {
  const query = usePublicQuery(`/products/${encodeURIComponent(id)}`);
  const product = query.data;
  return <Modal title={product?.name || 'Thông tin nông sản'} description="Quy cách đóng gói và tiêu chuẩn chất lượng do đơn vị cung cấp." onClose={onClose} className="public-product-dialog">
    {query.loading ? <p role="status">Đang tải thông tin sản phẩm…</p>
      : query.error ? <div role="alert"><p>{query.status === 404 ? 'Sản phẩm này hiện không được công khai.' : query.error}</p><button type="button" className="button button-secondary" onClick={query.refresh}>Thử lại</button></div>
      : product && <div className="public-detail-grid">
        <PublicPhoto key={`${product.id}:${product.imageVersion}`} product={product} />
        <div><p className="public-category">{product.categoryName} · {product.unitCode}</p><p className="public-product-code">{product.code}</p>
          <ProductSeason product={product} calendar={calendar} detail />
          <p className="public-detail-description">{product.publicDescription || 'Mô tả sản phẩm đang cập nhật.'}</p>
          <dl className="public-specifications"><dt><Package size={17} aria-hidden="true" />Quy cách đóng gói</dt><dd>{product.packagingSpecification || 'Chưa cập nhật'}</dd><dt><ShieldCheck size={17} aria-hidden="true" />Tiêu chuẩn chất lượng</dt><dd>{product.qualityStandard || 'Chưa cập nhật'}</dd></dl>
          {product.storageTemperatureMin != null && <p className="public-packaging">Bảo quản: {product.storageTemperatureMin} đến {product.storageTemperatureMax} °C</p>}
          <button type="button" className="button button-primary" onClick={onContact}>Thông tin liên hệ<ArrowUpRight size={16} aria-hidden="true" /></button>
        </div>
      </div>}
  </Modal>;
}
