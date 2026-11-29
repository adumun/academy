import { readdirSync, readFileSync } from 'node:fs';
import { join, relative, sep } from 'node:path';
import { fileURLToPath } from 'node:url';
import { classifyRoute, inspectKnowledgePage } from './knowledge-taxonomy.mjs';

const root = fileURLToPath(new URL('../src/content/docs/', import.meta.url));
function walk(dir) {
    return readdirSync(dir, { withFileTypes: true }).flatMap(entry =>
        entry.isDirectory() ? walk(join(dir, entry.name)) :
        entry.name.endsWith('.md') ? [join(dir, entry.name)] : []);
}
function route(path) {
    return '/' + relative(root, path).split(sep).join('/')
        .replace(/(^|\/)index\.md$/, '$1').replace(/\.md$/, '/');
}
function links(markdown) {
    const targets = new Set();
    let fence = null;
    for (const line of markdown.split(/\r?\n/)) {
        const m = line.match(/^ {0,3}(\x60{3,}|~{3,})(.*)$/);
        if (m) {
            if (!fence) { fence = m[1]; continue; }
            if (m[1][0] === fence[0] && m[1].length >= fence.length && !m[2].trim()) {
                fence = null; continue;
            }
        }
        if (fence) continue;
        for (const match of line.matchAll(/\]\((\/handbook\/[^)\s]*)\)/g)) {
            const opening = line.lastIndexOf('[', match.index);
            if (opening > 0 && line[opening - 1] === '!') continue;
            targets.add(match[1].split(/[?#]/)[0]);
        }
    }
    if (fence) throw new Error('Unclosed fence');
    return targets;
}
const graph = new Map();
for (const file of walk(join(root, 'handbook'))) {
    const url = route(file);
    const md = readFileSync(file, 'utf8');
    if (graph.has(url) || !classifyRoute(url)) throw new Error('Invalid route ' + url);
    const issues = inspectKnowledgePage(url, md);
    if (issues.length) throw new Error(url + ': ' + JSON.stringify(issues));
    graph.set(url, links(md));
}
for (const [source, targets] of graph) {
    for (const target of targets) if (!graph.has(target)) {
        throw new Error('Missing Handbook link: ' + source + ' -> ' + target);
    }
}
const visited = new Set();
const queue = ['/handbook/'];
while (queue.length) {
    const url = queue.shift();
    if (visited.has(url)) continue;
    if (!graph.has(url)) throw new Error('Missing navigation root ' + url);
    visited.add(url);
    for (const target of graph.get(url)) if (!visited.has(target)) queue.push(target);
}
const orphans = [...graph.keys()].filter(url => !visited.has(url)).sort();
if (orphans.length) throw new Error('Unreachable from Handbook index: ' + orphans.join(', '));
console.log('Handbook navigation: ' + visited.size + '/' + graph.size + ' routes reachable; taxonomy PASS');
