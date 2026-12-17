import { readFileSync } from 'node:fs';
import { createServer } from 'node:http';
import { pathToFileURL } from 'node:url';

const invitePath = /^\/chat\/v1\/[a-f0-9]{64}$/;
const hostPattern = /^(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z](?:[a-z0-9-]{0,61}[a-z0-9])?$/;
const bundlePattern = /^[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)+$/;
const androidPackagePattern = /^[A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z][A-Za-z0-9_]*)+$/;
const originOf = host => `https://${host}`;

export function configFromEnv(env) {
  function required(key, pattern) {
    const value = env[key];
    if (typeof value !== 'string' || !pattern.test(value) || /\s/.test(value)) {
      throw new Error(`Invalid or missing ${key}`);
    }
    return value;
  }

  const host = required('CHAT_INVITE_HOST', hostPattern);
  if (host.length > 253 || ['dot.li', 'paseo.li', 'test.li'].some(root => host === root || host.endsWith(`.${root}`))) {
    throw new Error('CHAT_INVITE_HOST must be a dedicated invite domain');
  }
  const androidPackage = required('ANDROID_PACKAGE_ID', androidPackagePattern);
  const androidFingerprint = required('ANDROID_SIGNING_SHA256', /^(?:[A-Fa-f0-9]{2}:){31}[A-Fa-f0-9]{2}$/).toUpperCase();
  const applePrefix = required('APPLE_APP_IDENTIFIER_PREFIX', /^[A-Z0-9]{10}$/);
  const iosBundle = required('IOS_BUNDLE_ID', bundlePattern);
  const clipBundle = required('IOS_CLIP_BUNDLE_ID', bundlePattern);
  const appStoreId = required('IOS_APP_STORE_ID', /^[1-9][0-9]+$/);
  if (!clipBundle.startsWith(`${iosBundle}.`)) {
    throw new Error('IOS_CLIP_BUNDLE_ID must be a child of IOS_BUNDLE_ID');
  }
  return { host, androidPackage, androidFingerprint, applePrefix, iosBundle, clipBundle, appStoreId };
}

export function createInviteServer(config, previewPng) {
  const { host, androidPackage, androidFingerprint, applePrefix, iosBundle, clipBundle, appStoreId } = config;
  const origin = originOf(host);
  const play = `https://play.google.com/store/apps/details?id=${androidPackage}`;
  const appStore = `https://apps.apple.com/app/id${appStoreId}`;
  const assetLinks = JSON.stringify([{
    relation: ['delegate_permission/common.handle_all_urls'],
    target: { namespace: 'android_app', package_name: androidPackage, sha256_cert_fingerprints: [androidFingerprint] },
  }]);
  const appleAssociation = JSON.stringify({
    applinks: { details: [{ appIDs: [`${applePrefix}.${iosBundle}`], components: [{ '/': '/chat/v1/*' }] }] },
    appclips: { apps: [`${applePrefix}.${clipBundle}`] },
  });
  const htmlHead = `<!doctype html>
<html lang="en"><head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="apple-itunes-app" content="app-id=${appStoreId}, app-clip-bundle-id=${clipBundle}, app-clip-display=card">
<meta property="og:title" content="Chat with me on Polkadot">
<meta property="og:image" content="${origin}/preview.png">
<title>Chat with your friend on Polkadot</title>
<style>
  :root { color-scheme: light dark; font: 1rem/1.55 system-ui, sans-serif; }
  main { max-width: 25rem; margin: 12vh auto; padding: 0 1.5rem; }
  h1 { font-size: 2rem; line-height: 1.15; }
  a, summary { display: inline-block; padding: .7rem 0; }
  details { margin: 1rem 0; }
</style>
</head><body><main><h1>Chat with your friend on Polkadot</h1>`;
  const ios = `<p>Open the invite preview to pick up this chat after setup.</p>
<details><summary>No invite preview?</summary>
<p>Get Polkadot, then reopen this invite from the message where you found it.</p>
<a href="${appStore}">Get Polkadot on the App Store</a></details>`;

  return createServer((request, response) => {
    function send(status, type, body, headers = {}) {
      response.writeHead(status, {
        'Content-Type': type,
        'X-Content-Type-Options': 'nosniff',
        'Referrer-Policy': 'no-referrer',
        ...headers,
      });
      response.end(request.method === 'HEAD' ? undefined : body);
    }

    if (request.method !== 'GET' && request.method !== 'HEAD') {
      return send(405, 'text/plain; charset=utf-8', 'Method not allowed', { Allow: 'GET, HEAD' });
    }
    switch (request.url) {
      case '/.well-known/assetlinks.json':
        return send(200, 'application/json', assetLinks);
      case '/.well-known/apple-app-site-association':
        return send(200, 'application/json', appleAssociation);
      case '/preview.png':
        return send(200, 'image/png', previewPng);
    }
    if (!invitePath.test(request.url)) {
      return send(404, 'text/plain; charset=utf-8', 'This invite could not be opened. Ask your friend to share it again.');
    }

    const ua = request.headers['user-agent'] ?? '';
    const isAndroid = /Android/i.test(ua);
    const isIos = /iPhone|iPad|iPod/i.test(ua);
    const playLink = `${play}&amp;referrer=${encodeURIComponent(origin + request.url)}`;
    const android = `<p>After you install Polkadot and finish setup, this chat will be ready for you.</p>
<a href="${playLink}">Get Polkadot on Google Play</a>`;
    return send(200, 'text/html; charset=utf-8', `${htmlHead}${isIos ? '' : android}${isAndroid ? '' : ios}</main></body></html>`, {
      'Cache-Control': 'no-store',
      'Content-Security-Policy': "default-src 'none'; style-src 'unsafe-inline'; frame-ancestors 'none'; base-uri 'none'",
      'X-Robots-Tag': 'noindex, nofollow',
      Vary: 'User-Agent',
    });
  });
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const config = configFromEnv(process.env);
  const preview = process.env.INVITE_PREVIEW_PNG ?? new URL('../../app/src/main/ic_launcher-playstore.png', import.meta.url);
  const server = createInviteServer(config, readFileSync(preview));
  server.listen(Number(process.env.PORT ?? '4382'), '127.0.0.1', () => {
    process.stdout.write(`Invite site listening on ${server.address().port}\n`);
  });
}
