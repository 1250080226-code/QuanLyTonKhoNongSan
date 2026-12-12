export const catalogs = {
  products: { title: 'Nông sản', singular: 'nông sản', path: '/nong-san', description: 'Quản lý mặt hàng, đơn vị tính và nguyên tắc xuất kho.' },
  categories: { title: 'Nhóm hàng', singular: 'nhóm hàng', path: '/nhom-hang', description: 'Phân loại nông sản để dễ tìm kiếm và quản lý.' },
  units: { title: 'Đơn vị tính', singular: 'đơn vị tính', path: '/don-vi-tinh', description: 'Thiết lập đơn vị cơ sở và độ chính xác của số lượng.' },
  suppliers: { title: 'Nhà cung cấp', singular: 'nhà cung cấp', path: '/nha-cung-cap', description: 'Thông tin các đối tác cung ứng nông sản cho kho.' },
  customers: { title: 'Khách hàng', singular: 'khách hàng', path: '/khach-hang', description: 'Thông tin đối tác nhận hàng khi xuất kho.' },
  locations: { title: 'Vị trí kho', singular: 'vị trí', path: '/vi-tri-kho', description: 'Sắp xếp vị trí bảo quản theo khu vực, kệ và tầng.' },
};

export function canEditCatalog(profile) {
  return profile.roleCodes.some((role) => ['ROLE_ADMIN', 'ROLE_WAREHOUSE_MANAGER'].includes(role));
}

export async function loadOptions(api, resource, params = {}, signal) {
  const rows = [];
  let page = 0;
  let totalPages;
  do {
    const { data } = await api.get(`/${resource}`, { params: { ...params, page, size: 100 }, signal });
    rows.push(...data.content);
    totalPages = data.totalPages;
    page += 1;
  } while (page < totalPages);
  return rows;
}

export function newCatalogRow(resource, warehouseId = '') {
  const common = { code: '', name: '', isActive: true };
  switch (resource) {
    case 'units': return { ...common, decimalPlaces: 3 };
    case 'products': return { ...common, categoryId: '', unitId: '', issueStrategy: 'FEFO', safetyStock: '0', storageNote: '', storageTemperatureMin: '', storageTemperatureMax: '', imageDataUrl: undefined, isPublished: false, publicDescription: '', packagingSpecification: '', qualityStandard: '', seasonMode: 'UNSPECIFIED', seasonMonths: [], seasonNote: '' };
    case 'suppliers': return { ...common, phone: '', address: '', imageDataUrl: undefined };
    case 'customers': return { ...common, phone: '', address: '' };
    case 'locations': return { code: '', warehouseId, areaName: '', rackName: '', tierName: '', isActive: true };
    default: return common;
  }
}

export function catalogPayload(resource, draft) {
  // Copy only editable fields; response-only identifiers cannot be submitted.
  const keys = Object.keys(newCatalogRow(resource));
  const body = Object.fromEntries(keys.map((key) => [key, draft[key]]));
  if (resource === 'units') body.decimalPlaces = Number(body.decimalPlaces);
  if (resource === 'products' && body.seasonMode && body.seasonMode !== 'MONTHLY') body.seasonMonths = [];
  if (draft.id) body.expectedVersion = draft.version;
  return body;
}
