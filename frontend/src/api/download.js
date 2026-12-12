import { apiMessage } from './client.js';

export async function fetchApiFile(api, path, params, signal) {
  let response;
  try { response = await api.get(path, { params, responseType: 'blob', signal }); }
  catch (failure) {
    if (failure.response?.data instanceof Blob) {
      try { const body = JSON.parse(await failure.response.data.text()); if (typeof body.message === 'string') throw new Error(body.message); }
      catch (error) { if (error instanceof SyntaxError) throw new Error(apiMessage(failure)); throw error; }
    }
    throw new Error(apiMessage(failure));
  }
  return response.data;
}

export async function downloadApiFile(api, path, params, filename) {
  const blob = await fetchApiFile(api, path, params);
  const url = URL.createObjectURL(blob);
  try {
    const link = document.createElement('a'); link.href = url; link.download = filename.replace(/[^A-Za-z0-9._-]/g, '_');
    document.body.appendChild(link); link.click(); link.remove();
  } finally { setTimeout(() => URL.revokeObjectURL(url), 30000); }
}
