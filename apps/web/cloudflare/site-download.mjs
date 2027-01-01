// A Next external rewrite follows the release redirect and proxies the entire ISO.
// Keep redirects and release metadata under the existing read-only MoOS service.
export function routeDownload(request, send = fetch) {
  const { pathname, searchParams } = new URL(request.url);
  const api = pathname === '/api/os/download';
  if (!api && !pathname.startsWith('/downloads/moos/')) return null;
  if (!['GET', 'HEAD'].includes(request.method)) {
    return new Response(null, { status: 405, headers: { Allow: 'GET, HEAD' } });
  }
  const target = new URL('https://moos-site.moalfarras-moos.workers.dev');
  target.pathname = pathname;
  if (api) {
    for (const key of ['type', 'asset']) {
      if (searchParams.has(key)) target.searchParams.set(key, searchParams.get(key));
    }
  }
  const headers = new Headers();
  for (const key of ['Range', 'If-None-Match', 'If-Modified-Since', 'If-Range']) {
    if (request.headers.has(key)) headers.set(key, request.headers.get(key));
  }
  return send(target, { method: request.method, headers, redirect: 'manual' });
}
