import http from 'node:http';
import fs from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const PORT = Number(process.env.APP_PORT || process.env.DEFAULT_APP_PORT || 3000);
const HOST = '0.0.0.0';

const STATIC_ROUTES = new Map([
  ['/', { file: path.join(__dirname, 'public', 'index.html'), type: 'text/html; charset=utf-8' }],
  ['/index.html', { file: path.join(__dirname, 'public', 'index.html'), type: 'text/html; charset=utf-8' }],
  ['/fonts/amiri.ttf', { file: path.join(__dirname, 'app', 'src', 'main', 'res', 'font', 'amiri.ttf'), type: 'font/ttf' }],
  ['/fonts/ibm-plex-sans-arabic.ttf', { file: path.join(__dirname, 'app', 'src', 'main', 'res', 'font', 'ibm_plex_sans_arabic.ttf'), type: 'font/ttf' }],
  ['/assets/emblem.jpg', { file: path.join(__dirname, 'app', 'src', 'main', 'res', 'drawable', 'ic_rasheed_emblem_1795921127244.jpg'), type: 'image/jpeg' }]
]);

async function collectKotlinFiles(dir, baseDir) {
  const results = [];
  let entries = [];
  try {
    entries = await fs.readdir(dir, { withFileTypes: true });
  } catch {
    return results;
  }
  for (const entry of entries) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      results.push(...(await collectKotlinFiles(full, baseDir)));
    } else if (entry.isFile() && entry.name.endsWith('.kt')) {
      const content = await fs.readFile(full, 'utf8');
      const lines = content === '' ? 0 : content.split('\n').length - (content.endsWith('\n') ? 1 : 0);
      results.push({
        path: path.relative(baseDir, full).replace(/\\/g, '/'),
        lines
      });
    }
  }
  return results.sort((a, b) => a.path.localeCompare(b.path));
}

async function buildProjectSummary() {
  const [metadataRaw, blueprintRaw, mainFiles, testFiles] = await Promise.all([
    fs.readFile(path.join(__dirname, 'metadata.json'), 'utf8').catch(() => '{}'),
    fs.readFile(path.join(__dirname, 'firebase-blueprint.json'), 'utf8').catch(() => '{}'),
    collectKotlinFiles(path.join(__dirname, 'app', 'src', 'main', 'java'), __dirname),
    collectKotlinFiles(path.join(__dirname, 'app', 'src', 'test', 'java'), __dirname)
  ]);

  const metadata = JSON.parse(metadataRaw);
  const blueprint = JSON.parse(blueprintRaw);

  const collections = Object.entries(blueprint.firestore || {}).map(([firestorePath, def]) => ({
    path: firestorePath,
    description: def.description || '',
    entity: typeof def.schema?.$ref === 'string' ? def.schema.$ref.split('/').pop() : ''
  }));

  const entities = Object.entries(blueprint.entities || {}).map(([name, def]) => ({
    name,
    description: def.description || '',
    requiredCount: Array.isArray(def.required) ? def.required.length : 0,
    propertyCount: def.properties ? Object.keys(def.properties).length : 0
  }));

  return {
    appName: metadata.name || 'رشيد',
    appDescription: metadata.description || '',
    runtime: 'Android (Kotlin + Jetpack Compose / Gradle)',
    mainKotlinCount: mainFiles.length,
    testKotlinCount: testFiles.length,
    mainFiles,
    testFiles,
    collections,
    entities
  };
}

const server = http.createServer(async (req, res) => {
  const reqUrl = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`);
  const pathname = reqUrl.pathname;

  if (req.method === 'GET' && pathname === '/api/health') {
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify({ ok: true }));
    return;
  }

  if (req.method === 'GET' && pathname === '/api/project-summary') {
    try {
      const summary = await buildProjectSummary();
      res.writeHead(200, {
        'Content-Type': 'application/json; charset=utf-8',
        'Cache-Control': 'no-store'
      });
      res.end(JSON.stringify(summary));
    } catch (error) {
      res.writeHead(500, { 'Content-Type': 'application/json; charset=utf-8' });
      res.end(JSON.stringify({ error: error instanceof Error ? error.message : 'Failed to load summary' }));
    }
    return;
  }

  const staticTarget = STATIC_ROUTES.get(pathname);
  if (req.method === 'GET' && staticTarget) {
    try {
      const data = await fs.readFile(staticTarget.file);
      res.writeHead(200, {
        'Content-Type': staticTarget.type,
        'Cache-Control': pathname === '/' || pathname === '/index.html' ? 'no-store' : 'public, max-age=3600'
      });
      res.end(data);
    } catch {
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end('Not found');
    }
    return;
  }

  res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
  res.end('Not found');
});

server.listen(PORT, HOST, () => {
  console.log(`Rasheed preview server listening on http://${HOST}:${PORT}`);
});
