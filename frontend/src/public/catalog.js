export function publicFilters(params) {
  const value = params.get('page') || '0';
  const page = /^[0-9]{1,9}$/.test(value) && Number(value) <= Math.floor(2147483647 / 12) ? Number(value) : 0;
  const category = params.get('category') || '';
  return { search: (params.get('search') || '').slice(0, 200).trim(), categoryId: /^[1-9][0-9]{0,18}$/.test(category) ? category : '', page, size: 12 };
}

export function publicImagePath(product) {
  return `/products/${encodeURIComponent(product.id)}/image?v=${encodeURIComponent(product.imageVersion)}`;
}
