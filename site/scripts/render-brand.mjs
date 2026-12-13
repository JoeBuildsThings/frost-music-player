// Renders public/og.png (1200x630), public/apple-touch-icon.png and public/favicon-32.png.
// Run after render-shots.mjs: node scripts/render-brand.mjs
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const require = createRequire(import.meta.url);
const { chromium } = require('playwright');
const here = path.dirname(fileURLToPath(import.meta.url));
const pub = path.resolve(here, '../public');

const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: 1300, height: 1000 }, deviceScaleFactor: 1 });
await page.goto('file://' + path.join(here, 'shots/og.html'));
await page.evaluate(() => document.fonts.ready);
await page.waitForFunction(() => [...document.images].every((i) => i.complete));
await page.locator('#og').screenshot({ path: path.join(pub, 'og.png') });
await page.locator('#fav').screenshot({ path: path.join(pub, 'apple-touch-icon.png'), omitBackground: true });
await page.locator('#fav32').screenshot({ path: path.join(pub, 'favicon-32.png'), omitBackground: true });
await browser.close();
console.log('rendered og.png and icons');
