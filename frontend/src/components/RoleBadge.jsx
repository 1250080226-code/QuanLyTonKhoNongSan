import { ShieldCheck, UserRound, Warehouse } from 'lucide-react';
import { roleNames } from './Brand.jsx';

const priority = ['ROLE_ADMIN', 'ROLE_WAREHOUSE_MANAGER', 'ROLE_STAFF'];
const icons = { ROLE_ADMIN: ShieldCheck, ROLE_WAREHOUSE_MANAGER: Warehouse, ROLE_STAFF: UserRound };

export function RoleBadge({ roleCodes, className = '' }) {
  const primary = priority.find(role => roleCodes.includes(role));
  const Icon = icons[primary] || UserRound;
  return <span className={`role-badge ${className}`} title={roleCodes.join(' · ')}>
    <Icon size={12} aria-hidden="true" />{roleNames[primary] || 'Tài khoản nội bộ'}
  </span>;
}
