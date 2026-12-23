// The app's lyrics, playable without any sound: press play, or tap a line to go there.
const box = document.querySelector<HTMLElement>('[data-lyrics]');
if (box) {
  const lines = [...box.querySelectorAll<HTMLButtonElement>('.line')];
  const play = box.querySelector<HTMLButtonElement>('[data-play]')!;
  const played = box.querySelector<HTMLElement>('[data-played]')!;
  const EACH = 2600;
  const total = lines.length * EACH;
  let at = 2 * EACH;
  let last = 0;
  let frame = 0;

  const draw = () => {
    const now = Math.min(lines.length - 1, Math.floor(at / EACH));
    lines.forEach((line, i) => (i === now ? line.setAttribute('aria-current', 'true') : line.removeAttribute('aria-current')));
    played.style.transform = `scaleX(${at / total})`;
  };
  const set = (on: boolean) => {
    cancelAnimationFrame(frame);
    box.classList.toggle('playing', on);
    play.setAttribute('aria-label', on ? 'Pause the lyrics' : 'Play the lyrics');
    if (on) {
      last = performance.now();
      frame = requestAnimationFrame(tick);
    }
  };
  const tick = (time: number) => {
    // A tab left in the background must not skip the song ahead when it comes back.
    at += Math.min(100, Math.max(0, time - last));
    last = time;
    if (at >= total) {
      at = 0;
      set(false);
    } else frame = requestAnimationFrame(tick);
    draw();
  };

  play.addEventListener('click', () => set(!box.classList.contains('playing')));
  lines.forEach((line, i) =>
    line.addEventListener('click', () => {
      at = i * EACH;
      draw();
      set(true);
    })
  );
  // Nobody is watching once it has scrolled away.
  new IntersectionObserver(([entry]) => {
    if (!entry.isIntersecting) set(false);
  }).observe(box);
  draw();
}
