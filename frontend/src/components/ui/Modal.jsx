import { useEffect, useId, useRef } from 'react';
import { createPortal } from 'react-dom';
import { X } from 'lucide-react';

let openDialogs = 0;
let originalOverflow = '';

export function Modal({ title, description, children, onClose, busy = false, className = '' }) {
  const ref = useRef(null);
  const close = useRef(onClose);
  const id = useId();
  close.current = onClose;
  function trapFocus(event) {
    event.stopPropagation();
    if (event.key !== 'Tab') return;
    const controls = [...ref.current.querySelectorAll('button, a[href], input, select, textarea, iframe, summary, [contenteditable="true"], [tabindex]:not([tabindex="-1"])')].filter(node => node.tabIndex >= 0 && !node.matches(':disabled') && node.getClientRects().length);
    if (!controls.length) { event.preventDefault(); ref.current.focus(); return; }
    const first = controls[0], last = controls[controls.length - 1];
    if (event.shiftKey && (document.activeElement === first || document.activeElement === ref.current)) { event.preventDefault(); last.focus(); }
    else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus(); }
  }
  useEffect(() => {
    const dialog = ref.current;
    const previous = document.activeElement;
    if (openDialogs++ === 0) { originalOverflow = document.body.style.overflow; document.body.style.overflow = 'hidden'; }
    dialog.showModal();
    (dialog.querySelector('[data-autofocus]') || dialog.querySelector('.dialog-content input, .dialog-content select, .dialog-content textarea') || dialog.querySelector('button'))?.focus();
    return () => {
      dialog.close();
      if (--openDialogs === 0) document.body.style.overflow = originalOverflow;
      if (previous instanceof HTMLElement && previous.isConnected) previous.focus();
    };
  }, []);
  return createPortal(<dialog ref={ref} className={`app-dialog ${className}`} aria-labelledby={id} aria-describedby={description ? `${id}-description` : undefined} aria-busy={busy} onKeyDown={trapFocus} onCancel={event => { event.preventDefault(); event.stopPropagation(); if (!busy) close.current(); }}>
    <header className="dialog-heading"><div><h2 id={id}>{title}</h2>{description && <p id={`${id}-description`}>{description}</p>}</div><button type="button" className="icon-button" onClick={onClose} disabled={busy} aria-label="Đóng hộp thoại"><X size={20} aria-hidden="true" /></button></header>
    <div className="dialog-content">{children}</div>
  </dialog>, document.getElementById('root'));
}
