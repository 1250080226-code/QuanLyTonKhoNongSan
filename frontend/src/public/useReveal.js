import { useEffect, useState } from 'react';

const REDUCED = '(prefers-reduced-motion: reduce)';

/**
 * Bật chuyển động khi cuộn cho trang công khai.
 * - Chỉ bật khi trình duyệt có IntersectionObserver và người xem KHÔNG chọn giảm chuyển động.
 * - Khi chưa bật (JS lỗi, máy cũ, giảm chuyển động), mọi nội dung hiển thị bình thường ngay từ đầu.
 * Trả về true nếu được phép chuyển động (dùng để gắn class gốc `public-motion`).
 */
export function useMotionAllowed() {
  const [allowed, setAllowed] = useState(false);
  useEffect(() => {
    if (typeof globalThis.IntersectionObserver !== 'function' || !globalThis.matchMedia) return undefined;
    const media = globalThis.matchMedia(REDUCED);
    const sync = () => setAllowed(!media.matches);
    sync();
    media.addEventListener?.('change', sync);
    return () => media.removeEventListener?.('change', sync);
  }, []);
  return allowed;
}

/**
 * Gắn class `is-revealed` cho mọi phần tử `[data-reveal]` trong `root` khi chúng đi vào màn hình.
 * `deps` thay đổi (ví dụ lọc / chuyển trang) thì quét lại các phần tử mới.
 * Thứ tự xuất hiện so le lấy từ thuộc tính style `--reveal-index` do component đặt sẵn.
 */
export function useReveal(rootRef, enabled, deps = []) {
  useEffect(() => {
    const root = rootRef.current;
    if (!root) return undefined;
    const targets = [...root.querySelectorAll('[data-reveal]:not(.is-revealed)')];
    if (!enabled) { targets.forEach(node => node.classList.add('is-revealed')); return undefined; }
    const observer = new IntersectionObserver(entries => {
      for (const entry of entries) {
        if (!entry.isIntersecting) continue;
        entry.target.classList.add('is-revealed');
        observer.unobserve(entry.target);
      }
    }, { rootMargin: '0px 0px -8% 0px', threshold: 0.08 });
    targets.forEach(node => observer.observe(node));
    return () => observer.disconnect();
  // eslint-disable-next-line react-hooks/exhaustive-deps -- deps do nơi gọi quyết định (bộ lọc, trang, số dòng)
  }, [rootRef, enabled, ...deps]);
}
