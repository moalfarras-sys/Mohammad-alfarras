import assert from 'node:assert/strict';
import test from 'node:test';
import { routeDownload } from './site-download.mjs';

test('release redirect stays a redirect without site cookies or arbitrary parameters', async () => {
  const req = new Request('https://moalfarras.de/api/os/download?type=iso&asset=signature&private=1',
    { headers: { Cookie: 'private', Authorization: 'private' } });
  const reply = await routeDownload(req, (url, init) => {
    assert.equal(url.href, 'https://moos-site.moalfarras-moos.workers.dev/api/os/download?type=iso&asset=signature');
    assert.equal(init.redirect, 'manual');
    assert.deepEqual([...init.headers], []);
    return Response.redirect('https://example.org/verified.sig', 307);
  });
  assert.equal(reply.status, 307);
});

test('metadata stays on the release service and application routes stay with Next', () => {
  assert.equal(routeDownload(new Request('https://moalfarras.de/ar/moos')), null);
  assert.equal(routeDownload(new Request('https://moalfarras.de/api/os/download', { method: 'POST' })).status, 405);
  const req = new Request('https://moalfarras.de/downloads/moos/latest-moos.json', { method: 'HEAD' });
  assert.equal(routeDownload(req, (url, init) => {
    assert.equal(init.method, 'HEAD');
    assert.equal(url.pathname, '/downloads/moos/latest-moos.json');
    return new Response(null);
  }).status, 200);
});
