export function compactRecordCode(value) {
  if (value === null || value === undefined || value === '') return '—';
  const characters = [...String(value)];
  return characters.length <= 22 ? characters.join('') : `${characters.slice(0, 13).join('')}…${characters.slice(-8).join('')}`;
}
