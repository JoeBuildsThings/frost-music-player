// As on Home in the app: the small bar only shows once the big button has scrolled away.
const dock = document.querySelector<HTMLElement>('.dock');
const big = document.querySelectorAll('[data-get]');
if (dock) {
  const seen = new Set<Element>();
  const watch = new IntersectionObserver((entries) => {
    for (const e of entries) e.isIntersecting ? seen.add(e.target) : seen.delete(e.target);
    dock.inert = seen.size > 0;
  });
  big.forEach((button) => watch.observe(button));
}
