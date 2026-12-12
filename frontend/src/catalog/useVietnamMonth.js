import { useEffect, useState } from 'react';
import { nextVietnamMonthDelay, vietnamMonth } from './seasonality.js';

export function useVietnamMonth() {
  const [calendar, setCalendar] = useState(() => vietnamMonth());
  useEffect(() => {
    let timer;
    function refresh() {
      clearTimeout(timer);
      const now = new Date();
      const next = vietnamMonth(now);
      setCalendar(current => current.year === next.year && current.month === next.month ? current : next);
      timer = setTimeout(refresh, Math.min(nextVietnamMonthDelay(now) + 25, 2147483647));
    }
    refresh();
    document.addEventListener('visibilitychange', refresh);
    window.addEventListener('focus', refresh);
    window.addEventListener('pageshow', refresh);
    return () => {
      clearTimeout(timer);
      document.removeEventListener('visibilitychange', refresh);
      window.removeEventListener('focus', refresh);
      window.removeEventListener('pageshow', refresh);
    };
  }, []);
  return calendar;
}
