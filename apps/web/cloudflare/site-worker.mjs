import app from '../.open-next/worker.js';
import { routeDownload } from './site-download.mjs';

const worker = {
  fetch(request, env, ctx) {
    return routeDownload(request) ?? app.fetch(request, env, ctx);
  },
};
export default worker;
