import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// https://vitejs.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    // Phase 2+: frontend calls /api/... and Vite forwards to the Spring Boot backend.
    // This avoids CORS config during development.
    proxy: {
      '/api': 'http://localhost:8080'
    }
  }
});