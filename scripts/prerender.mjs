// After `vite build`: write a static HTML file per route with its own <title>, description, canonical and
// social tags (so crawlers and link previews see real metadata), plus sitemap.xml and robots.txt.
import fs from 'node:fs';
import path from 'node:path';

const dist = path.resolve('dist');
const routes = JSON.parse(fs.readFileSync('content/routes.json', 'utf8'));
const site = JSON.parse(fs.readFileSync('content/site.json', 'utf8'));
const base = (process.env.SITE_URL || site.config.siteUrl || '').replace(/\/$/, '');
const template = fs.readFileSync(path.join(dist, 'index.html'), 'utf8');
const esc = (s) => s.replace(/&/g, '&amp;').replace(/"/g, '&quot;').replace(/</g, '&lt;');

for (const r of routes) {
  const url = base + (r.path === '/' ? '/' : r.path);
  const set = (html, re, rep) => { if (!re.test(html)) throw new Error(`template is missing ${re}`); return html.replace(re, rep); };
  let html = template;
  html = set(html, /<title>.*?<\/title>/s, `<title>${esc(r.title)}</title>`);
  html = set(html, /<meta name="description" content="[^"]*"\s*\/?>/, `<meta name="description" content="${esc(r.description)}" />`);
  html = set(html, /<meta property="og:title" content="[^"]*"\s*\/?>/, `<meta property="og:title" content="${esc(r.title)}" />`);
  html = set(html, /<meta property="og:description" content="[^"]*"\s*\/?>/, `<meta property="og:description" content="${esc(r.description)}" />`);
  // Canonical URLs only make sense with a real site URL; without one the placeholder tag is dropped.
  html = set(html, /<link rel="canonical" href="[^"]*"\s*\/?>/, base ? `<link rel="canonical" href="${esc(url)}" />` : '');
  if (base) html = html.replace('content="/og-image.jpg"', `content="${base}/og-image.jpg"`);
  const out = r.path === '/' ? path.join(dist, 'index.html') : path.join(dist, r.path, 'index.html');
  fs.mkdirSync(path.dirname(out), { recursive: true });
  fs.writeFileSync(out, html);
}

if (base) {
  const urls = routes.map((r) => `  <url><loc>${base}${r.path === '/' ? '/' : r.path}</loc></url>`).join('\n');
  fs.writeFileSync(path.join(dist, 'sitemap.xml'), `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${urls}\n</urlset>\n`);
}
fs.writeFileSync(path.join(dist, 'robots.txt'), `User-agent: *\nAllow: /\n${base ? `Sitemap: ${base}/sitemap.xml\n` : ''}`);
console.log(`prerendered ${routes.length} routes${base ? ' with sitemap' : ' (set SITE_URL or content/site.json config.siteUrl for canonical URLs and sitemap)'}`);
