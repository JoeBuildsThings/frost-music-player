import type { APIRoute } from 'astro';
import { latestRelease, REPO_URL, RELEASES_URL } from '../lib/release';

export const GET: APIRoute = async ({ site }) => {
  const r = await latestRelease();
  const version = r.version ? `Latest version: ${r.version}${r.sizeLabel ? `, ${r.sizeLabel} APK` : ''}.` : '';
  const body = `# Frost Music Player

> A free, open source Android music player for audio files already on the phone. Synced lyrics, six themes, Android Auto, home screen widgets, equalizer and backups. No account, no ads, no analytics. Android 6.0 or newer. GNU GPL 3.0.

${version}

## Links

- [Website](${site!.href})
- [Download the APK](${r.apkUrl})
- [All releases](${RELEASES_URL})
- [Source code](${REPO_URL})
- [Privacy policy](${new URL('/privacy', site).href})

## Network use

Frost contacts two servers only: LRCLIB (lrclib.net) for the lyrics of songs that carry none of their own, sending the title, artist, album and length of that song, which can be turned off; and GitHub, at most every 6 hours, to check for updates, sending nothing about the user.
`;
  return new Response(body, { headers: { 'Content-Type': 'text/plain; charset=utf-8' } });
};
