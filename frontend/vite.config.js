import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import postcss from './postcss.config.js';

export default defineConfig({
  plugins: [react()],
  css: { postcss },
  optimizeDeps: { include: ['fflate', 'qrcode.react', 'jsbarcode'] },
  server: {
    proxy: { '/api': { target: 'http://127.0.0.1:8080', changeOrigin: false } },
  },
});
