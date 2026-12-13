# Frost website

The landing page for Frost Music Player. Astro and Tailwind, static output, no client JavaScript.

```bash
npm ci
npm run dev        # http://localhost:4321
npm run build      # static site in dist/
npm run shots      # re-render the phone shots, theme tiles, share image and icons (needs Playwright)
```

* **Release data** (version, APK size, SHA-256) is read from the latest GitHub release at build time. If GitHub cannot be reached the page links to the releases page and leaves the numbers out.
* **Phone shots are stand-ins** drawn in `scripts/shots/screens.html` from the app's own palettes, glass and textures. The songs, artists, lyrics and covers in them are invented. Swap in real screenshots by replacing the files in `src/assets/shots/`.
* **Fonts:** Big Shoulders Display and Atkinson Hyperlegible Next, both under the SIL Open Font License, self-hosted in `public/fonts/`.
* **Deploys:** Vercel builds `site/` on every push to main and makes a preview for other branches. `.github/workflows/site.yml` type-checks, builds and runs Lighthouse with hard limits.
* **Headers:** `vercel.json` sets a strict Content Security Policy, HSTS and the other security headers.
