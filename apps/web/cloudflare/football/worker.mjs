// The canonical domain routes here. The origin alias is deliberately outside that rule.
const origin = 'https://mohammad-alfarras.vercel.app/api/football';
const lifetime = 60;

export default {
  async fetch(request, env, ctx) {
    if (new URL(request.url).pathname !== '/api/football') return new Response(null, { status: 404 });
    if (!['GET', 'HEAD'].includes(request.method)) return new Response(null, { status: 405, headers: { Allow: 'GET, HEAD' } });

    // The origin handler takes no arguments. All widget clients read the same public feed.
    const key = new Request(new URL('/api/football', request.url).href);
    const cache = caches.default;
    const cached = await cache.match(key);
    if (cached) return widgetResponse(cached, request.method, 'hit');

    const response = await fetch(origin, { headers: { Accept: 'application/json' }, redirect: 'manual' });
    const policy = response.headers.get('Cache-Control') || '';
    const age = Number(response.headers.get('Age') || 0);
    if (response.status === 200 && response.headers.get('Content-Type')?.startsWith('application/json')
        && !response.headers.has('Set-Cookie') && /\bpublic\b/i.test(policy)
        && !/private|no-store|no-cache/i.test(policy) && age >= 0 && age < lifetime) {
      const copy = new Response(response.clone().body, response);
      copy.headers.delete('Age');
      copy.headers.set('Cache-Control', 'public, max-age=' + Math.floor(lifetime - age));
      ctx.waitUntil(cache.put(key, copy));
    }
    return widgetResponse(response, request.method, 'miss');
  }
};

function widgetResponse(response, method, status) {
  const result = new Response(method === 'HEAD' ? null : response.body, response);
  result.headers.set('X-Football-Cache', status);
  result.headers.set('Cache-Control', 'no-store');
  result.headers.delete('Age');
  return result;
}
