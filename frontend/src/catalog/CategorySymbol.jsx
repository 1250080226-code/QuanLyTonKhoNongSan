import { Apple, Carrot, Layers, Leaf, Wheat } from 'lucide-react';
import { normalizeSearch } from '../components/navigation.js';

export function CategorySymbol({ name }) {
  const text = normalizeSearch(name || '');
  const Icon = /trai cay|hoa qua/.test(text) ? Apple : /ngu coc|gao|hat|kho/.test(text) ? Wheat : /cu qua|rau cu/.test(text) ? Carrot : /rau|la/.test(text) ? Leaf : Layers;
  return <span className="category-symbol" aria-hidden="true"><Icon size={21} /></span>;
}
