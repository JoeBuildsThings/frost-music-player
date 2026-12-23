# Frost website

The landing page for Frost Music Player. Astro and Tailwind, static output, and under 3 KB of JavaScript for the theme picker, the lyrics and the download bar.

```bash
npm ci
npm run dev        # http://localhost:4321
npm run build      # static site in dist/
npm run brand      # re-render the share image and icons (needs Playwright)
```

* **Release data** (version, APK size, SHA-256) is read from the latest GitHub release at build time. If GitHub cannot be reached the page links to the releases page and leaves the numbers out.
* **The page wears the app's themes.** `src/styles/themes.css` holds the six palettes from the app's `Color.kt`, and `public/looks/` the app's own surfaces. Change a palette in the app and copy it here too.
* **Phone pictures are the real app,** drawn by its own Compose code, one per screen and theme in `src/assets/app/<screen>-<theme>.webp`. Only the theme on show is downloaded.
* **Songs, artists, lyrics and covers in them are invented.** The covers come from `scripts/covers/covers.mjs`. Never publish a picture with a real album cover in it.
* **Fonts:** Anybody and Onest, the app's own, both under the SIL Open Font License, cut down to Latin letters in `public/fonts/`.
* **Deploys:** Vercel builds `site/` on every push to main and makes a preview for other branches. `.github/workflows/site.yml` type-checks, builds and runs Lighthouse with hard limits.
* **Headers:** `vercel.json` sets a strict Content Security Policy, HSTS and the other security headers.
