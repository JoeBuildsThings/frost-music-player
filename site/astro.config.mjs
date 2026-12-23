import { defineConfig } from 'astro/config';
import sitemap from '@astrojs/sitemap';
import tailwindcss from '@tailwindcss/vite';

// Canonical origin. SITE_URL wins (set it when a custom domain is added); on Vercel the
// production domain is provided at build time; the last value is the expected default.
const site =
  process.env.SITE_URL ||
  (process.env.VERCEL_PROJECT_PRODUCTION_URL && `https://${process.env.VERCEL_PROJECT_PRODUCTION_URL}`) ||
  'https://frost-music-player.vercel.app';

export default defineConfig({
  site,
  trailingSlash: 'never',
  build: { format: 'file', inlineStylesheets: 'always' },
  integrations: [sitemap()],
  // Scripts stay files of their own: the Content Security Policy allows none inside the page.
  vite: { plugins: [tailwindcss()], build: { assetsInlineLimit: 0 } },
});
