import react from '@vitejs/plugin-react';
import fs from 'fs';
import path from 'path';
import type {IncomingMessage, ServerResponse} from 'http';
import {defineConfig, type Plugin, type ProxyOptions} from 'vite';

const PROXY_LOOP_HEADER = 'x-nh-proxy-hop';

function normalizeBasePath(raw?: string): string {
  const trimmed = (raw || '/').trim();
  if (!trimmed || trimmed === '/') {
    return '/';
  }
  const withLeading = trimmed.startsWith('/') ? trimmed : `/${trimmed}`;
  return withLeading.endsWith('/') ? withLeading : `${withLeading}/`;
}

function parseTomcatTarget() {
  const explicitTarget = (process.env.VITE_TOMCAT_URL || '').trim();
  const rawUrl = (explicitTarget || 'http://localhost:8086/next-horizon').replace(/\/+$/, '');
  const parsed = new URL(rawUrl);
  const envContext = (process.env.VITE_TOMCAT_CONTEXT_PATH || '').trim();
  const pathFromUrl = parsed.pathname === '/' ? '' : parsed.pathname.replace(/\/+$/, '');
  const contextPath = envContext
    ? (envContext.startsWith('/') ? envContext : `/${envContext}`).replace(/\/+$/, '')
    : pathFromUrl;

  const targetPort = parsed.port || (parsed.protocol === 'https:' ? '443' : '80');
  const hostIsLocal = parsed.hostname === 'localhost' || parsed.hostname === '127.0.0.1';
  const hostProxyPort = (process.env.PORT || '').trim();
  // A host reverse proxy (e.g. Cloud Run/AI Studio nginx on PORT=8080 -> Vite:3000) and Tomcat cannot share
  // the same localhost port; avoid proxying /api back into the host's own reverse proxy.
  const isHostSelfProxyLoop = hostIsLocal && hostProxyPort !== '' && hostProxyPort === targetPort;

  return {
    origin: parsed.origin,
    contextPath,
    isHostSelfProxyLoop,
  };
}

function sendBackendUnavailableJson(res: ServerResponse, message: string) {
  if (res.headersSent || res.writableEnded) {
    return;
  }
  res.writeHead(503, {'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store'});
  res.end(JSON.stringify({success: false, message, data: null, errors: null}));
}

/**
 * Handles two dev-only safety cases without mocking any API:
 * 1. If the host container's own reverse proxy shares the default Tomcat port (e.g., PORT=8080)
 *    and VITE_TOMCAT_URL was not explicitly set, immediately return an honest HTTP 503 JSON response
 *    instead of entering an infinite self-proxy loop (socket hang up / ECONNRESET).
 * 2. If a proxied /api request loops back with X-NH-Proxy-Hop, break the loop immediately with HTTP 503.
 *
 * When real Apache Tomcat 9 is running locally, requests proxy straight through untouched.
 */
function apiProxySafetyPlugin(
  targetDescription: string,
  basePath: string,
  contextPath: string,
  skipProxyForSelfLoop: boolean
): Plugin {
  const prefixedApi = basePath !== '/' ? `${basePath}api` : null;
  const contextApi = contextPath ? `${contextPath}/api` : null;
  return {
    name: 'nh-api-proxy-safety',
    apply: 'serve',
    configureServer(server) {
      server.middlewares.use((req: IncomingMessage, res: ServerResponse, next: () => void) => {
        const rawUrl = (req.url || '').split('?')[0];
        const isApiCall =
          rawUrl === '/api' ||
          rawUrl.startsWith('/api/') ||
          (prefixedApi !== null && (rawUrl === prefixedApi || rawUrl.startsWith(`${prefixedApi}/`))) ||
          (contextApi !== null && (rawUrl === contextApi || rawUrl.startsWith(`${contextApi}/`)));
        if (isApiCall && (skipProxyForSelfLoop || req.headers[PROXY_LOOP_HEADER])) {
          sendBackendUnavailableJson(
            res,
            `The Java Servlet API (/api) is not reachable at ${targetDescription}. Deploy the Maven WAR to Apache Tomcat 9 connected to Oracle AI Database 26ai Free, or set VITE_TOMCAT_URL to a running Tomcat 9 server.`
          );
          return;
        }
        next();
      });
    },
  };
}

export default defineConfig(() => {
  const basePath = normalizeBasePath(process.env.VITE_BASE_PATH);
  const {origin, contextPath, isHostSelfProxyLoop} = parseTomcatTarget();
  const targetDescription = `${origin}${contextPath}`;

  const createApiProxy = (matchPrefix: string): ProxyOptions => ({
    target: origin,
    changeOrigin: true,
    secure: false,
    proxyTimeout: 4000,
    timeout: 4000,
    rewrite: (reqPath: string) => {
      const suffix = reqPath.slice(matchPrefix.length);
      return `${contextPath}/api${suffix}`;
    },
    ...(contextPath
      ? {
          cookiePathRewrite: {
            [contextPath]: '/',
          },
        }
      : {}),
    configure(proxy) {
      proxy.on('proxyReq', (proxyReq) => {
        proxyReq.setHeader(PROXY_LOOP_HEADER, '1');
      });
      proxy.on('error', (_err, _req, res) => {
        if ('writeHead' in res) {
          sendBackendUnavailableJson(
            res,
            `The Java Servlet API (/api) is not reachable at ${targetDescription}. Deploy the Maven WAR to Apache Tomcat 9 connected to Oracle AI Database 26ai Free.`
          );
        }
      });
    },
  });

  const proxy: Record<string, ProxyOptions> = {};
  if (!isHostSelfProxyLoop) {
    proxy['/api'] = createApiProxy('/api');
    if (basePath !== '/') {
      const prefixedApi = `${basePath}api`;
      proxy[prefixedApi] = createApiProxy(prefixedApi);
    }
  }

  return {
    base: basePath,
    plugins: [
      apiProxySafetyPlugin(targetDescription, basePath, contextPath, isHostSelfProxyLoop),
      react(),
      // Copies src/assets into dist/ so base-relative URLs like
      // `${BASE_URL}src/assets/images/...` resolve in production WAR builds.
      {
        name: 'copy-unbundled-src-assets',
        apply: 'build',
        closeBundle(error?: Error): void {
          if (error) {
            return;
          }
          const distDir = path.resolve(import.meta.dirname, 'dist');
          const srcAssets = path.resolve(import.meta.dirname, 'src/assets');
          const distAssets = path.resolve(distDir, 'src/assets');
          if (fs.existsSync(distDir) && fs.existsSync(srcAssets)) {
            fs.cpSync(srcAssets, distAssets, {recursive: true, force: true});
          }
        },
      },
    ],
    optimizeDeps: {
      include: ['react', 'react-dom', 'react-dom/client', 'lucide-react', 'react-router-dom', 'chart.js', 'react-chartjs-2'],
    },
    resolve: {
      dedupe: ['react', 'react-dom'],
      alias: {
        '@': path.resolve(import.meta.dirname, '.'),
      },
    },
    server: {
      port: 3000,
      host: '0.0.0.0',
      hmr: process.env.DISABLE_HMR !== 'true',
      watch: process.env.DISABLE_HMR === 'true' ? null : {},
      proxy,
    },
    build: {
      outDir: 'dist',
      emptyOutDir: true,
    },
  };
});
