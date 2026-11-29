import { readFileSync, readdirSync } from 'node:fs';
import { join, relative, sep } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('../', import.meta.url));
const docs = join(root, 'src/content/docs');
const examples = join(root, 'examples/java/handbook');
const load = name => JSON.parse(readFileSync(join(examples, name), 'utf8'));
const canonical = [...load('snippets.json'), ...load('maven-snippets.json')];
const sql = load('sql-snippets.json');
const tools = load('tool-snippets.json');
const reviewed = load('editorial-review.json');
const remaining = load('verification-inventory.json');
const allowed = new Set(['conceptual','structured-data','navigation','sql-procedure','tool-procedure']);
const pages = new Map();
for (const entry of canonical) {
    if (pages.has(entry.page)) throw new Error('Duplicate page: ' + entry.page);
    pages.set(entry.page, 'canonical-source');
}
for (const entry of sql) {
    if (pages.has(entry.page)) throw new Error('Duplicate SQL page: ' + entry.page);
    pages.set(entry.page, 'sql-source');
}
for (const entry of tools) {
    if (pages.has(entry.page)) throw new Error('Duplicate tool page: ' + entry.page);
    pages.set(entry.page, 'tool-source');
}
for (const entry of reviewed) {
    if (pages.has(entry.page) || !['conceptual','navigation'].includes(entry.strategy) ||
        entry.status !== 'editorial-reviewed' ||
        !['observation','change','case','expected','limitation'].every(k => typeof entry[k] === 'string' && entry[k].trim())) {
        throw new Error('Invalid editorial review: ' + entry.page);
    }
    const md = readFileSync(join(docs, entry.page), 'utf8');
    const heading = entry.strategy === 'navigation' ? '## Verificación y alcance' : '## Comprobación razonada';
    if (!md.includes(heading + '\n\n' + entry.change)) {
        throw new Error('Editorial review no longer matches published reasoning: ' + entry.page);
    }
    pages.set(entry.page, 'editorial-reviewed');
}
for (const entry of remaining) {
    if (pages.has(entry.page) || !allowed.has(entry.strategy) ||
        entry.status !== 'pending-review' || !entry.notes.trim()) throw new Error('Invalid pending page: ' + entry.page);
    pages.set(entry.page, entry.strategy);
}
function walk(dir) {
    return readdirSync(dir, { withFileTypes: true }).flatMap(entry =>
        entry.isDirectory() ? walk(join(dir, entry.name)) : entry.name.endsWith('.md') || entry.name.endsWith('.mdx') ? [join(dir, entry.name)] : []);
}
// Parse outer fences only: a Markdown example can contain literal Java/XML fences.
function executableFences(markdown) {
    let open = null;
    const languages = [];
    for (const line of markdown.split(/\r?\n/)) {
        const match = line.match(/^ {0,3}(`{3,}|~{3,})([^\n]*)$/);
        if (!match) continue;
        const fence = match[1], info = match[2].trim();
        if (open) {
            if (fence[0] === open[0] && fence.length >= open.length && !info) open = null;
        } else {
            open = fence;
            languages.push(info.split(/\s+/)[0].toLowerCase());
        }
    }
    if (open) throw new Error('Unclosed fence');
    return languages;
}
const actual = walk(join(docs, 'handbook')).map(path => relative(docs, path).split(sep).join('/'));
for (const page of actual) {
    if (!pages.has(page)) throw new Error('Unclassified page: ' + page);
    const langs = executableFences(readFileSync(join(docs, page), 'utf8'));
    const javaXmlCount = langs.filter(l => l === 'java' || l === 'xml').length;
    const entry = canonical.find(x => x.page === page);
    if (entry) {
        const n = entry.snippets.filter(x => ['java','xml'].includes(x.language || 'java')).length;
        if (javaXmlCount !== n) throw new Error('Unregistered Java/XML fence: ' + page);
    } else if (javaXmlCount) throw new Error('Page with unregistered Java/XML: ' + page);
    const toolEntry = tools.find(x => x.page === page);
    if (toolEntry) {
        const actualTools = langs.filter(l => ['json','bash','markdown','powershell'].includes(l)).sort();
        const expectedTools = toolEntry.snippets.map(x => x.language).sort();
        if (JSON.stringify(actualTools) !== JSON.stringify(expectedTools)) throw new Error('Unregistered tool fence: ' + page);
    }
    const sqlEntry = sql.find(x => x.page === page);
    if (sqlEntry && langs.filter(l => l === 'sql').length !== sqlEntry.snippets.length) throw new Error('Unregistered SQL fence: ' + page);
}
for (const page of pages.keys()) if (!actual.includes(page)) throw new Error('Missing page: ' + page);
console.log('Handbook inventory: ' + actual.length + ' pages; ' + canonical.length + ' canonical-source; ' + sql.length + ' sql-source; ' + tools.length + ' tool-source; ' + reviewed.length + ' editorial-reviewed; ' + remaining.length + ' pending-review PASS');
for (const strategy of allowed) console.log(strategy + ': ' + remaining.filter(x => x.strategy === strategy).length);
