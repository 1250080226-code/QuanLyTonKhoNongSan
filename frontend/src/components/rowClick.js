/**
 * Cho phép bấm cả dòng bảng để mở chi tiết, nhưng không chặn các nút/link/ô nhập bên trong dòng
 * và không kích hoạt khi người dùng đang bôi đen chữ (ví dụ sao chép mã phiếu).
 * Nút "Xem" trong dòng vẫn giữ nguyên để dùng bàn phím và trình đọc màn hình.
 */
export function rowClick(open, disabled = false) {
  return {
    className: disabled ? undefined : 'is-clickable',
    onClick: event => {
      if (disabled) return;
      if (event.target.closest('button, a, input, select, textarea, summary, label, [role="button"]')) return;
      if (globalThis.getSelection?.()?.toString()) return;
      open();
    },
  };
}
