// The latest GitHub release, read once at build time so the page states the real version,
// size and checksum. If GitHub cannot be reached the page falls back to the releases page
// and leaves the numbers out rather than guessing them.
export const REPO = 'JoeBuildsThings/frost-music-player';
export const REPO_URL = `https://github.com/${REPO}`;
export const RELEASES_URL = `${REPO_URL}/releases/latest`;

export interface Release {
  version: string | null;
  apkUrl: string;
  sizeLabel: string | null;
  sizeBytes: number | null;
  sha256: string | null;
  publishedISO: string | null;
}

const FALLBACK: Release = { version: null, apkUrl: RELEASES_URL, sizeLabel: null, sizeBytes: null, sha256: null, publishedISO: null };

let cached: Promise<Release> | undefined;

export function latestRelease(): Promise<Release> {
  cached ??= load();
  return cached;
}

async function load(): Promise<Release> {
  try {
    const url = `https://api.github.com/repos/${REPO}/releases/latest`;
    const headers: Record<string, string> = { Accept: 'application/vnd.github+json', 'User-Agent': 'frost-site-build' };
    const ask = (h: Record<string, string>) => fetch(url, { headers: h, signal: AbortSignal.timeout(8000) });
    let res = process.env.GITHUB_TOKEN ? await ask({ ...headers, Authorization: `Bearer ${process.env.GITHUB_TOKEN}` }) : await ask(headers);
    // A token that is wrong for this repo should not cost the page its numbers: retry without it.
    if (res.status === 401 && process.env.GITHUB_TOKEN) res = await ask(headers);
    if (!res.ok) throw new Error(`GitHub answered ${res.status}`);
    const data = await res.json();
    const apk = (data.assets ?? []).find((a: { name: string }) => a.name.endsWith('.apk'));
    const expected = `https://github.com/${REPO}/releases/download/`;
    if (!apk || typeof apk.browser_download_url !== 'string' || !apk.browser_download_url.startsWith(expected)) {
      throw new Error('no APK asset on the latest release');
    }
    const digest = typeof apk.digest === 'string' && /^sha256:[0-9a-f]{64}$/.test(apk.digest) ? apk.digest.slice(7) : null;
    return {
      version: String(data.tag_name ?? '').replace(/^v/, '') || null,
      apkUrl: apk.browser_download_url,
      sizeBytes: apk.size,
      sizeLabel: `${(apk.size / 1_000_000).toFixed(1)} MB`,
      sha256: digest,
      publishedISO: data.published_at ?? null,
    };
  } catch (err) {
    console.warn(`[release] using the fallback link: ${(err as Error).message}`);
    return FALLBACK;
  }
}
