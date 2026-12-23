// Choosing a theme changes the whole page. The new pictures are loaded first, so nothing pops in.
import { themes } from '../lib/themes';

const root = document.documentElement;
const inputs = document.querySelectorAll<HTMLInputElement>('input[name="look"]');
const bar = document.querySelector<HTMLMetaElement>('meta[name="theme-color"]');
const still = matchMedia('(prefers-reduced-motion: reduce)');
const wait = (ms: number) => new Promise((done) => setTimeout(done, ms));
let wanted = 'frost';
let from: { x: number; y: number } | null = null;

/** Loads what the reader is about to see in this look: the surface and the phones near the screen. */
function prepare(id: string): Promise<unknown> {
  const jobs: Promise<unknown>[] = [];
  document.querySelectorAll<HTMLElement>('.phone').forEach((phone) => {
    const box = phone.getBoundingClientRect();
    if (box.bottom < 0 || box.top > innerHeight) return;
    const picture = phone.querySelector<HTMLImageElement>(`[data-for="${id}"]`);
    if (!picture) return;
    picture.loading = 'eager';
    jobs.push(picture.decode());
  });
  const surface = new Image();
  surface.src = `/looks/${id}.webp`;
  jobs.push(surface.decode());
  return Promise.allSettled(jobs);
}

async function wear(id: string) {
  const look = themes.find((t) => t.id === id);
  if (!look) return;
  wanted = id;
  await Promise.race([prepare(id), wait(1500)]);
  if (wanted !== id) return;
  const change = () => {
    root.dataset.theme = id;
    if (bar) bar.content = look.base;
  };
  if (still.matches || !document.startViewTransition) return change();
  root.style.setProperty('--x', `${from?.x ?? innerWidth / 2}px`);
  root.style.setProperty('--y', `${from?.y ?? innerHeight / 2}px`);
  document.startViewTransition(change);
}

inputs.forEach((input) => {
  const label = input.closest('label')!;
  label.addEventListener('pointerenter', () => void prepare(input.value), { once: true });
  input.addEventListener('change', () => {
    const box = label.querySelector('img')!.getBoundingClientRect();
    from = { x: box.left + box.width / 2, y: box.top + box.height / 2 };
    void wear(input.value);
  });
  // A browser may bring a choice back when the page is opened again.
  if (input.checked && input.value !== 'frost') void wear(input.value);
});
