import { useEffect, useRef, useState } from 'react';
import { useSession } from '../auth/SessionContext.jsx';
import { readProductImageFile } from './productImages.js';
import { Building2 } from 'lucide-react';

export function ProductImage({ product, preview, large = false, resource = 'products' }) {
  const { api } = useSession();
  const [image, setImage] = useState(null);
  const [failedSource, setFailedSource] = useState(null);
  const supplier = resource === 'suppliers';
  const key = `${resource}:${product.id}:${product.imageVersion}`;
  useEffect(() => {
    if (preview !== undefined || !product.hasImage || !product.id) return;
    const controller = new AbortController();
    let objectUrl;
    let live = true;
    api.get(`/${resource}/${product.id}/image`, { responseType: 'blob', signal: controller.signal })
      .then(({ data }) => {
        if (!live) return;
        objectUrl = URL.createObjectURL(data);
        setImage({ key, source: objectUrl });
      }).catch(() => { if (live) setImage({ key, source: '' }); });
    return () => {
      live = false;
      controller.abort();
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [api, product.id, product.hasImage, key, preview, resource]);
  const source = preview !== undefined ? preview : product.hasImage && image?.key === key ? image.source : '';
  return <span className={`product-image${large ? ' product-image-large' : ''}${supplier ? ' supplier-logo' : ''}`}>
    {source && failedSource !== source
      ? <img src={source} alt={`${supplier ? 'Logo' : 'Ảnh'} ${product.name || (supplier ? 'nhà cung cấp' : 'nông sản')}`} width={large ? 112 : 48} height={large ? 112 : 48} onError={() => setFailedSource(source)} />
      : <span role="img" aria-label={`Chưa có ${supplier ? 'logo' : 'ảnh'} cho ${product.name || (supplier ? 'nhà cung cấp' : 'nông sản')}`} className="product-image-placeholder">
        {supplier ? <Building2 aria-hidden="true" /> : <svg viewBox="0 0 32 32" fill="none" aria-hidden="true"><rect x="4" y="4" width="24" height="24" rx="4" /><circle cx="11" cy="11" r="2" /><path d="m5 24 8-8 5 5 4-4 6 7" /></svg>}
      </span>}
  </span>;
}

export function ProductImageField({ draft, setDraft, resource = 'products' }) {
  const input = useRef(null);
  const alive = useRef(true);
  const [error, setError] = useState('');
  const supplier = resource === 'suppliers';
  const fieldId = supplier ? 'supplier-logo' : 'product-image';
  useEffect(() => { alive.current = true; return () => { alive.current = false; }; }, []);
  async function choose(event) {
    const file = event.target.files?.[0];
    if (!file) return;
    setError('');
    input.current.setCustomValidity('');
    setDraft((current) => ({ ...current, imageReading: true }));
    try {
      const imageDataUrl = await readProductImageFile(file);
      if (alive.current) setDraft((current) => ({ ...current, imageDataUrl }));
    } catch (failure) {
      if (alive.current) {
        setError(failure.message);
        input.current.value = '';
        input.current.setCustomValidity(failure.message);
      }
    } finally {
      if (alive.current) setDraft((current) => ({ ...current, imageReading: false }));
    }
  }
  function remove() {
    setDraft((current) => ({ ...current, imageDataUrl: '' }));
    input.current.value = '';
    input.current.setCustomValidity('');
    setError('');
  }
  const hasImage = draft.imageDataUrl !== undefined ? Boolean(draft.imageDataUrl) : draft.hasImage;
  return <div className="field product-image-field">
    <label htmlFor={`${fieldId}-file`}>{supplier ? 'Logo nhà cung cấp' : 'Ảnh đại diện'} (không bắt buộc)</label>
    <div className="product-image-editor">
      <ProductImage product={draft} preview={draft.imageDataUrl} resource={resource} large />
      <div className="product-image-controls">
        <input ref={input} id={`${fieldId}-file`} type="file" accept="image/png,image/jpeg" onChange={choose} aria-describedby={`${fieldId}-hint ${fieldId}-error`} />
        <small id={`${fieldId}-hint`}>Một ảnh PNG hoặc JPEG, tối đa 2 MB. {supplier ? 'Logo' : 'Ảnh'} được lưu khi bạn chọn “Lưu thông tin”.</small>
        {(hasImage || error) && <button className="button button-quiet" type="button" onClick={remove}>{supplier ? 'Gỡ logo' : 'Gỡ ảnh'}</button>}
      </div>
    </div>
    <span id={`${fieldId}-error`}>{error && <span role="alert" className="error-message">{error}</span>}</span>
  </div>;
}
