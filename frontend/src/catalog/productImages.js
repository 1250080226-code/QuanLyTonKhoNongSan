export function validateProductImageFile(file) {
  if (!file || !['image/png', 'image/jpeg'].includes(file.type)) {
    throw new Error('Chọn ảnh định dạng PNG hoặc JPEG.');
  }
  if (file.size <= 0 || file.size > 2 * 1024 * 1024) {
    throw new Error('Ảnh phải có dung lượng lớn hơn 0 và không quá 2 MB.');
  }
}

export function readProductImageFile(file) {
  validateProductImageFile(file);
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(reader.result);
    reader.onerror = () => reject(new Error('Không đọc được ảnh. Hãy chọn lại tệp.'));
    reader.onabort = () => reject(new Error('Đã hủy đọc ảnh.'));
    reader.readAsDataURL(file);
  });
}
