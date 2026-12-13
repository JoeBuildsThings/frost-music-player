// Renders the stand-in phone shots and theme tiles from scripts/shots/screens.html into
// src/assets/shots as high quality WebP sources. Astro makes the served sizes at build time.
// Run: npm run shots   (needs Playwright with Chromium on the machine)
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import sharp from 'sharp';

const require = createRequire(import.meta.url);
const { chromium } = require('playwright');
const here = path.dirname(fileURLToPath(import.meta.url));
const out = path.resolve(here, '../src/assets/shots');

const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: 1400, height: 1000 }, deviceScaleFactor: 2 });
await page.goto('file://' + path.join(here, 'shots/screens.html'));
await page.waitForSelector('body[data-ready="1"]');
await page.evaluate(() => document.fonts.ready);
const ids = await page.$$eval('.phone, .tile', (els) => els.map((e) => e.id));
for (const id of ids) {
  const png = await page.locator('#' + id).screenshot();
  await sharp(png).webp({ quality: 92, effort: 6 }).toFile(path.join(out, id.replace(/^shot-/, '') + '.webp'));
  console.log('rendered', id);
}
await browser.close();
