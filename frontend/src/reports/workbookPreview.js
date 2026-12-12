import { unzipSync, strFromU8 } from 'fflate';
import { formatDecimal } from './reports.js';

export function extractWorkbookXml(bytes, maximumSize = 12000000) {
  if (bytes.byteLength > 10000000) throw new Error('File vượt giới hạn xem trước.');
  let total = 0;
  let oversized = false;
  const files = unzipSync(bytes, { filter(file) {
    if (!['xl/worksheets/sheet1.xml', 'xl/sharedStrings.xml', 'xl/styles.xml'].includes(file.name)) return false;
    total += file.originalSize;
    if (total > maximumSize) { oversized = true; return false; }
    return true;
  } });
  if (oversized) throw new Error('Trang tính vượt giới hạn xem trước.');
  if (!files['xl/worksheets/sheet1.xml']) throw new Error('Không tìm thấy trang tính trong file Excel.');
  return { sheet: strFromU8(files['xl/worksheets/sheet1.xml']), strings: files['xl/sharedStrings.xml'] ? strFromU8(files['xl/sharedStrings.xml']) : null, styles: files['xl/styles.xml'] ? strFromU8(files['xl/styles.xml']) : null };
}

export function columnIndex(reference) {
  const letters = /^([A-Z]{1,3})[1-9][0-9]*$/.exec(reference)?.[1];
  if (!letters) throw new Error('Địa chỉ cột Excel không hợp lệ.');
  const index = [...letters].reduce((sum, letter) => sum * 26 + letter.charCodeAt(0) - 64, 0) - 1;
  if (index >= 128) throw new Error('Số cột vượt giới hạn xem trước.');
  return index;
}
export function columnName(index) {
  let value = '';
  for (let n = index + 1; n > 0; n = Math.floor((n - 1) / 26)) value = String.fromCharCode(65 + (n - 1) % 26) + value;
  return value;
}

export function parseWorkbookPreview(xml, Parser = globalThis.DOMParser) {
  const parse = text => {
    if (/<!DOCTYPE|<!ENTITY/i.test(text)) throw new Error('Nội dung XML không được hỗ trợ.');
    const document = new Parser().parseFromString(text, 'application/xml');
    if (document.getElementsByTagName('parsererror').length) throw new Error('Không đọc được trang tính Excel.');
    return document;
  };
  const strings = xml.strings ? [...parse(xml.strings).getElementsByTagName('si')].map(node => [...node.getElementsByTagName('t')].map(text => text.textContent).join('')) : [];
  const styles = xml.styles ? parse(xml.styles) : null;
  const fills = styles ? [...styles.getElementsByTagName('fill')].map(node => {
    const rgb = node.getElementsByTagName('fgColor')[0]?.getAttribute('rgb');
    return /^FF[0-9A-F]{6}$/i.test(rgb || '') ? `#${rgb.slice(2)}` : undefined;
  }) : [];
  const formats = styles?.getElementsByTagName('cellXfs')[0]?.getElementsByTagName('xf');
  const sheet = parse(xml.sheet);
  const all = [...sheet.getElementsByTagName('row')];
  let columns = 0;
  const rows = all.slice(0, 52).map(node => {
    const cells = [];
    for (const cell of node.getElementsByTagName('c')) {
      const index = columnIndex(cell.getAttribute('r'));
      const type = cell.getAttribute('t');
      const raw = type === 'inlineStr' ? [...cell.getElementsByTagName('t')].map(text => text.textContent).join('') : cell.getElementsByTagName('v')[0]?.textContent || '';
      const style = cell.getAttribute('s');
      const format = formats?.[Number(style)];
      const text = type === 's' ? strings[Number(raw)] ?? '' : type === 'n' && (['164', '165'].includes(format?.getAttribute('numFmtId')) || ['2', '3'].includes(style)) ? formatDecimal(raw) : raw;
      cells[index] = { text, heading: style === '1', background: fills[Number(format?.getAttribute('fillId'))] };
      columns = Math.max(columns, index + 1);
    }
    return { number: node.getAttribute('r'), cells };
  });
  return { rows, columns, totalRows: all.length };
}
