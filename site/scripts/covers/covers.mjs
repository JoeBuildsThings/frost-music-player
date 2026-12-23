// Ten record covers drawn for the website, for songs and artists that do not exist. The app
// pictures on the site use these, so nobody else's artwork is ever published with it.
// Run: node scripts/covers/covers.mjs <output folder>   (needs Playwright with Chromium)
import { createRequire } from 'node:module';
import { mkdirSync } from 'node:fs';
import path from 'node:path';

const S = 1000;
const range = (n) => Array.from({ length: n }, (_, i) => i);
const wave = (y, amp, len, shift) => {
  let d = `M-50 ${y}`;
  for (let x = -50; x <= S + 50; x += 20) d += ` L${x} ${(y + Math.sin((x + shift) / len) * amp).toFixed(1)}`;
  return `${d} L1050 1050 L-50 1050Z`;
};
const flower = (x, y, r, petals, fill, eye) =>
  `<g transform="translate(${x} ${y})">${range(petals).map((i) => `<ellipse rx="${r * 0.3}" ry="${r * 0.52}" cy="${-r * 0.5}" fill="${fill}" transform="rotate(${(i * 360) / petals})"/>`).join('')}<circle r="${r * 0.26}" fill="${eye}"/></g>`;

const covers = {
  harbour: `<rect width="1000" height="1000" fill="#F4C9A0"/><circle cx="500" cy="470" r="270" fill="#E4512B"/>
    ${['#1F6F78', '#17565F', '#114049', '#0C2C35', '#081D25'].map((c, i) => `<path d="${wave(520 + i * 92, 24 + i * 5, 62 + i * 14, i * 140)}" fill="${c}"/>`).join('')}
    <path d="M455 484 h150 l-34 52 h-88z" fill="#0A1A20"/><path d="M520 484 v-150 l74 128 h-74z" fill="#FFF3E0"/><path d="M508 484 v-120 l-46 98 h46z" fill="#FFF3E0"/>`,
  danfo: `<rect width="1000" height="1000" fill="#F6B700"/><path d="M0 700h1000v44H0zM0 780h1000v44H0z" fill="#161412"/>
    <rect x="150" y="190" width="700" height="600" rx="70" fill="#F6B700" stroke="#161412" stroke-width="22"/>
    <rect x="215" y="260" width="570" height="220" rx="30" fill="#BFE3E6" stroke="#161412" stroke-width="18"/><path d="M500 260v220" stroke="#161412" stroke-width="14"/>
    <circle cx="358" cy="414" r="50" fill="#5A2F1D"/><path d="M270 480c0-52 176-52 176 0z" fill="#D8402B"/><circle cx="650" cy="420" r="44" fill="#3B1E13"/><path d="M572 480c0-46 156-46 156 0z" fill="#1E7A4C"/>
    <path d="M150 560h700v40H150zM150 636h700v40H150z" fill="#161412"/><circle cx="248" cy="620" r="54" fill="#FFF6DA" stroke="#161412" stroke-width="18"/><circle cx="752" cy="620" r="54" fill="#FFF6DA" stroke="#161412" stroke-width="18"/>
    <rect x="205" y="790" width="120" height="96" rx="16" fill="#161412"/><rect x="675" y="790" width="120" height="96" rx="16" fill="#161412"/>`,
  suns: `<rect width="1000" height="1000" fill="#F3B6C4"/><circle cx="350" cy="380" r="300" fill="#E23B2E"/><circle cx="640" cy="430" r="240" fill="#F58A1F" style="mix-blend-mode:multiply"/><circle cx="520" cy="700" r="210" fill="#FFD64A" style="mix-blend-mode:multiply"/><path d="M0 860 C250 800 420 930 640 870 S900 840 1000 880 V1000H0z" fill="#7A1F3D"/>`,
  engines: `<rect width="1000" height="1000" fill="#EFE6D2"/>${range(13).map((i) => `<circle cx="${500 + i * 14}" cy="${500 - i * 9}" r="${440 - i * 33}" fill="${i % 2 ? '#EFE6D2' : '#12352B'}"/>`).join('')}<circle cx="674" cy="388" r="26" fill="#F0532D"/>`,
  mainland: `<rect width="1000" height="1000" fill="#3A1D5C"/><rect y="250" width="1000" height="330" fill="#8E2F6B"/><rect y="410" width="1000" height="170" fill="#E8574A"/><circle cx="690" cy="500" r="120" fill="#FFC861"/>
    <rect y="580" width="1000" height="420" fill="#1C1038"/><path d="M0 330 L1000 520 V556 L0 420z" fill="#120A26"/>${range(9).map((i) => { const x = 40 + i * (150 - i * 5); return `<path d="M${x} ${380 + i * 21} h${44 - i * 4} V${860 - i * 34} h-${44 - i * 4}z" fill="#120A26"/>`; }).join('')}
    ${range(6).map((i) => `<rect x="${600 + (i % 2) * 24 - i * 8}" y="${612 + i * 40}" width="${180 - i * 14}" height="12" rx="6" fill="#FFC861"/>`).join('')}`,
  rain: `<rect width="1000" height="1000" fill="#4F7FB8"/>${range(64).map((i) => { const x = (i * 173) % 1100, y = (i * 271) % 1000; return `<path d="M${x} ${y} l-34 104" stroke="${i % 3 ? '#8FB6DE' : '#DCEBF8'}" stroke-width="${i % 3 ? 7 : 10}" stroke-linecap="round"/>`; }).join('')}
    <path d="M210 610a290 290 0 0 1 580 0c-32-40-112-40-145 0c-32-40-112-40-145 0c-32-40-112-40-145 0c-33-40-113-40-145 0z" fill="#E2382F"/><path d="M500 320v-34M500 600v230a52 52 0 0 1-104 0" stroke="#151B2B" stroke-width="20" fill="none" stroke-linecap="round"/>`,
  garden: `<rect width="1000" height="1000" fill="#201A3C"/>${range(16).map((i) => flower(125 + (i % 4) * 250, 125 + Math.floor(i / 4) * 250, 122, [6, 8, 5, 7][(i * 3) % 4], ['#FF7A59', '#F7D046', '#7DD3C0', '#F4F0E6', '#B78CF2'][(i * 7) % 5], ['#201A3C', '#F4F0E6', '#FF7A59'][(i * 5) % 3])).join('')}`,
  enamel: `<rect width="1000" height="1000" fill="#C65A36"/><rect y="690" width="1000" height="310" fill="#8F3A20"/><ellipse cx="470" cy="800" rx="270" ry="34" fill="#6E2A15"/>
    <path d="M700 430h70a90 90 0 0 1 90 90v40a90 90 0 0 1-90 90h-90" fill="none" stroke="#F7F3EA" stroke-width="46"/><path d="M230 300h480l-34 480q-4 26-30 26H294q-26 0-30-26z" fill="#F7F3EA"/><ellipse cx="470" cy="300" rx="240" ry="52" fill="#1D3F94"/><ellipse cx="470" cy="304" rx="210" ry="38" fill="#3A1F14"/>
    <path d="M250 560h441l-5 60H254z" fill="#1D3F94"/>`,
  radio: `<rect width="1000" height="1000" fill="#0F5B46"/>${[[180, 0.9], [820, 1.1]].map(([x, k]) => `<g transform="translate(${x} 420) scale(${k})"><path d="M-14 0 Q10 260 -30 600 H34 Q44 260 14 0z" fill="#0A3B2E"/>${[-150, -110, -70, -30, 10].map((a) => `<path d="M0 0 Q110 -70 260 10 Q120 -10 0 0z" fill="#F2C14E" transform="rotate(${a})"/>`).join('')}</g>`).join('')}
    <path d="M620 470 L760 250" stroke="#F4EBD7" stroke-width="12" stroke-linecap="round"/><rect x="190" y="460" width="620" height="380" rx="46" fill="#D93A2B"/><rect x="190" y="460" width="620" height="380" rx="46" fill="none" stroke="#7E1A14" stroke-width="14"/>
    <circle cx="372" cy="650" r="130" fill="#F4EBD7"/>${range(4).map((i) => `<circle cx="372" cy="650" r="${112 - i * 28}" fill="none" stroke="#7E1A14" stroke-width="10"/>`).join('')}<rect x="545" y="530" width="210" height="90" rx="14" fill="#F4EBD7"/><path d="M660 536v78" stroke="#D93A2B" stroke-width="10"/><circle cx="590" cy="720" r="38" fill="#F4EBD7"/><circle cx="706" cy="720" r="38" fill="#F2C14E"/>`,
  mango: `<rect width="1000" height="1000" fill="#F6E3B4"/>${range(9).map((i) => { const x = 170 + (i % 3) * 330, y = 180 + Math.floor(i / 3) * 325; return `<g transform="translate(${x} ${y}) rotate(${[-18, 24, 8, 30, -26, 12, -8, 20, -32][i]})"><path d="M0-118c78-6 126 58 112 128c-12 66-66 108-126 100c-66-8-104-66-92-132c8-52 50-92 106-96z" fill="${['#F28C1B', '#E9552B', '#FFB52E'][(i * 2) % 3]}"/><path d="M-62 30c-8-60 18-92 60-104" stroke="#FFF1CC" stroke-width="16" fill="none" stroke-linecap="round" opacity=".75"/><path d="M4-116c10-46 54-72 112-62c-20 48-62 66-112 62z" fill="#1F7A4D"/></g>`; }).join('')}`,
};

const out = path.resolve(process.argv[2] ?? 'covers');
mkdirSync(out, { recursive: true });
const { chromium } = createRequire(import.meta.url)('playwright');
const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: S, height: S } });
for (const [name, art] of Object.entries(covers)) {
  await page.setContent(`<style>body{margin:0}svg{display:block}</style><svg xmlns="http://www.w3.org/2000/svg" width="${S}" height="${S}" viewBox="0 0 ${S} ${S}">
    <filter id="g" x="0" y="0" width="1" height="1"><feTurbulence type="fractalNoise" baseFrequency=".8" numOctaves="2" seed="4"/><feColorMatrix values="0 0 0 0 .1  0 0 0 0 .08  0 0 0 0 .06  0 0 0 -1.6 1.02"/></filter>
    ${art}<rect width="${S}" height="${S}" filter="url(#g)" opacity=".22"/></svg>`);
  await page.screenshot({ path: path.join(out, `${name}.png`) });
}
await browser.close();
