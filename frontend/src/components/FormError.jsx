import { useEffect, useRef } from 'react';
import { CircleAlert } from 'lucide-react';

export function FormError({ message }) {
  const notice = useRef(null);
  useEffect(() => { if (message) notice.current?.focus(); }, [message]);
  if (!message) return null;
  return <div ref={notice} className="error-message form-error" role="alert" tabIndex={-1}><CircleAlert size={18} aria-hidden="true" /><div><strong>Chưa thể hoàn tất thao tác</strong><p>{message}</p></div></div>;
}
