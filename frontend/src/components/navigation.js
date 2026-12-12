export const normalizeSearch = value => value.normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd').replace(/Đ/g, 'D').toLowerCase().trim();

export function navigationFor(profile) {
  const manager = profile.roleCodes.some(role => ['ROLE_ADMIN', 'ROLE_WAREHOUSE_MANAGER'].includes(role));
  return [
    ...(manager ? [{ path: '/tong-quan', label: 'Tổng quan', icon: 'dashboard', group: 'Điều hành' }] : []),
    { path: '/', label: 'Kho được cấp', icon: 'warehouse', group: 'Điều hành' },
    { path: '/nhap-kho', label: 'Nhập kho', icon: 'receipt', group: 'Nghiệp vụ' },
    { path: '/xuat-kho', label: 'Xuất kho', icon: 'issue', group: 'Nghiệp vụ' },
    { path: '/yeu-cau-xuat', label: 'Yêu cầu xuất của khách', icon: 'request', group: 'Nghiệp vụ' },
    { path: '/kiem-tra-chat-luong', label: 'Kiểm tra chất lượng', icon: 'inspection', group: 'Nghiệp vụ' },
    { path: '/kiem-ke', label: 'Kiểm kê', icon: 'count', group: 'Nghiệp vụ' },
    { path: '/ton-kho', label: 'Tồn kho', icon: 'stock', group: 'Nghiệp vụ' },
    { path: '/chat-luong-lo', label: 'Lô hàng & chất lượng', icon: 'quality', group: 'Nghiệp vụ' },
    { path: '/bao-cao', label: 'Báo cáo và cảnh báo', icon: 'report', group: 'Nghiệp vụ' },
    { path: '/nong-san', label: 'Nông sản', icon: 'product', group: 'Danh mục' },
    { path: '/nhom-hang', label: 'Nhóm hàng', icon: 'category', group: 'Danh mục' },
    { path: '/don-vi-tinh', label: 'Đơn vị tính', icon: 'unit', group: 'Danh mục' },
    { path: '/nha-cung-cap', label: 'Nhà cung cấp', icon: 'supplier', group: 'Danh mục' },
    { path: '/khach-hang', label: 'Khách hàng', icon: 'customer', group: 'Danh mục' },
    { path: '/vi-tri-kho', label: 'Vị trí kho', icon: 'location', group: 'Danh mục' },
    ...(profile.roleCodes.includes('ROLE_ADMIN') ? [{ path: '/nguoi-dung', label: 'Quản lý người dùng', icon: 'users', group: 'Hệ thống' }] : []),
    { path: '/tai-khoan', label: 'Tài khoản', icon: 'account', group: 'Hệ thống' },
  ];
}

export function findNavigation(profile, query) {
  const normalized = normalizeSearch(query);
  return navigationFor(profile).filter(row => normalizeSearch(row.label).includes(normalized));
}
