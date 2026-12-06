import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';

const dist = new URL('../dist/', import.meta.url);
const html = readFileSync(new URL('index.html', dist), 'utf8');
const readRoute = route => new URL(route.replace(/^\//, '') + 'index.html', dist);

assert.match(html, /Aprende construyendo\. Avanza demostrando\./, 'Approved landing promise');
for (const name of ['academy-home-intents', 'academy-home-paths', 'academy-home-projects']) {
  assert.match(html, new RegExp('class=["\']' + name + '["\']>\\s*<ul(?:\\s[^>]*)?>'), name + ': semantic card list is rendered');
}
for (const phrase of ['Aprender', 'Consultar', 'Practicar', 'Construir', 'Demostrar', 'Certificar', 'Skip Learning', 'Aprende primero', 'En desarrollo', 'En diseño']) {
  assert.ok(html.includes(phrase), 'Missing landing content: ' + phrase);
}
const routes = [
  '/handbook/', '/handbook/foundations/programs/', '/handbook/java/programming/',
  '/handbook/sql/relational-model/', '/handbook/java/jdbc/', '/handbook/java/javafx/',
  '/handbook/tools/maven/', '/handbook/architecture/',
  '/paths/software-developer/', '/paths/dsy1102/',
  '/projects/', '/projects/petcare/', '/projects/mediahub/', '/projects/time-capsule-fx/',
];
for (const route of routes) {
  assert.ok(html.includes('href="' + route + '"') || html.includes("href='" + route + "'"), 'Missing landing link: ' + route);
  const target = readRoute(route);
  assert.ok(existsSync(target), 'Missing generated page: ' + route);
  assert.ok(!readFileSync(target, 'utf8').includes('class="academy-home-marker"'), 'Home-only marker leaked into ' + route);
}
assert.ok(html.includes('https://academic-labs.adumun.cl/'), 'Legacy Academic Labs entry retained');
assert.ok(html.includes('no cobra ni emite certificaciones'), 'Unimplemented commerce and certifications disclosed');
console.log('PASS: generated Academy landing, semantic lists, 14 internal destinations, existing Labs entry, capability disclosures and home-only scope.');
