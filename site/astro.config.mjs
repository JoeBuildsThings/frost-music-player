import { defineConfig } from 'astro/config';
import sitemap from '@astrojs/sitemap';
import tailwindcss from '@tailwindcss/vite';

// Canonical origin, the address search engines and link previews are given. Set SITE_URL when
// a custom domain is added.
const site = process.env.SITE_URL || 'https://frostmusicplayer.vercel.app';

export default defineConfig({
  site,
  trailingSlash: 'never',
  build: { format: 'file', inlineStylesheets: 'always' },
  integrations: [sitemap()],
  // Scripts stay files of their own: the Content Security Policy allows none inside the page.
  vite: { plugins: [tailwindcss()], build: { assetsInlineLimit: 0 } },
});
