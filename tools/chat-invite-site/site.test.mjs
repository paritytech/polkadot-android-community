import assert from 'node:assert/strict';
import { once } from 'node:events';
import { after, before, test } from 'node:test';
import { configFromEnv, createInviteServer } from './site.mjs';

const fixture = {
  CHAT_INVITE_HOST: 'invite.example.org',
  ANDROID_PACKAGE_ID: 'io.example.polkadot.gp',
  ANDROID_SIGNING_SHA256: Array(32).fill('AB').join(':'),
  APPLE_APP_IDENTIFIER_PREFIX: 'A1B2C3D4E5',
  IOS_BUNDLE_ID: 'io.example.polkadot',
  IOS_CLIP_BUNDLE_ID: 'io.example.polkadot.Clip',
  IOS_APP_STORE_ID: '12345678',
};
const path = `/chat/v1/${'0a'.repeat(32)}`;
const server = createInviteServer(configFromEnv(fixture), Buffer.from([0x89, 0x50]));
let origin;
before(async () => {
  server.listen(0, '127.0.0.1');
  await once(server, 'listening');
  origin = `http://127.0.0.1:${server.address().port}`;
});
after(() => new Promise(resolve => server.close(resolve)));

test('Android CTA forwards exactly the canonical invite to the configured Play package', async () => {
  const response = await fetch(origin + path, { headers: { 'User-Agent': 'Android Chrome' } });
  assert.equal(response.status, 200);
  assert.equal(response.headers.get('referrer-policy'), 'no-referrer');
  const page = await response.text();
  const href = /href="(https:\/\/play\.google\.com\/[^\"]+)"/.exec(page)?.[1];
  assert.ok(href);
  const target = new URL(href.replaceAll('&amp;', '&'));
  assert.equal(target.searchParams.get('id'), fixture.ANDROID_PACKAGE_ID);
  assert.equal(target.searchParams.get('referrer'), `https://${fixture.CHAT_INVITE_HOST}${path}`);
  assert.doesNotMatch(page, /apps\.apple\.com/);
});

test('iPhone page advertises the same clip and parent that the association file authorizes', async () => {
  const response = await fetch(origin + path, { headers: { 'User-Agent': 'iPhone Safari' } });
  const page = await response.text();
  assert.match(page, /app-id=12345678, app-clip-bundle-id=io\.example\.polkadot\.Clip, app-clip-display=card/);
  assert.match(page, /og:image.*https:\/\/invite\.example\.org\/preview\.png/);
  assert.doesNotMatch(page, /play\.google\.com/);
  const associationResponse = await fetch(`${origin}/.well-known/apple-app-site-association`, { redirect: 'error' });
  assert.equal(associationResponse.headers.get('content-type'), 'application/json');
  const association = await associationResponse.json();
  assert.deepEqual(association, {
    applinks: { details: [{ appIDs: ['A1B2C3D4E5.io.example.polkadot'], components: [{ '/': '/chat/v1/*' }] }] },
    appclips: { apps: ['A1B2C3D4E5.io.example.polkadot.Clip'] },
  });
});

test('Android association grants only link handling to the intended signing certificate', async () => {
  const response = await fetch(`${origin}/.well-known/assetlinks.json`, { redirect: 'error' });
  assert.deepEqual(await response.json(), [{
    relation: ['delegate_permission/common.handle_all_urls'],
    target: {
      namespace: 'android_app', package_name: fixture.ANDROID_PACKAGE_ID,
      sha256_cert_fingerprints: [fixture.ANDROID_SIGNING_SHA256],
    },
  }]);
});

test('malformed and unrelated paths have no store redirect or banner', async () => {
  for (const invalid of ['/chat/v1/bad', `${path}?next=https://other.example`, `${path}/`, '/other']) {
    const response = await fetch(origin + invalid, { redirect: 'error' });
    assert.equal(response.status, 404, invalid);
    assert.doesNotMatch(await response.text(), /app-clip|play\.google\.com/);
  }
});

test('a different app cannot be declared as the clip and brand domains cannot be reused', () => {
  assert.throws(() => configFromEnv({ ...fixture, IOS_CLIP_BUNDLE_ID: 'io.example.other.Clip' }), /IOS_CLIP_BUNDLE_ID/);
  assert.throws(() => configFromEnv({ ...fixture, CHAT_INVITE_HOST: 'invite.paseo.li' }), /CHAT_INVITE_HOST/);
});
