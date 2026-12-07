import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { published, topics, courses, validateCatalog, activityUrl, executionUrl } from '../src/data/academic-labs/catalog.mjs';
const catalog = readFileSync(new URL('../src/data/academic-labs/catalog.json',import.meta.url));
const source=JSON.parse(readFileSync(new URL('../src/data/academic-labs/source.json',import.meta.url),'utf8'));
const blob=createHash('sha1').update('blob '+catalog.length+'\0').update(catalog).digest('hex');
assert.equal(blob,source.blob,'snapshot must match the pinned Git blob');
const raw=JSON.parse(catalog);
assert.throws(()=>validateCatalog({...raw,activities:[...raw.activities,raw.activities[0]]}),/Duplicate/);
assert.throws(()=>validateCatalog({...raw,activities:[{...raw.activities[0],path:'//invalid.example/'}]}),/Invalid/);
assert.throws(()=>validateCatalog({...raw,activities:[{...raw.activities[0],topicIds:['missing']}]}),/Invalid/);
const html=route=>readFileSync(new URL('../dist/'+route.replace(/^\//,'')+'index.html',import.meta.url),'utf8');
const landing=html('/labs/'), explore=html('/labs/explore/');
assert.ok(landing.includes('action="/labs/explore/"'));
for(const a of published){
  assert.ok(explore.includes('href="'+activityUrl(a)+'"'),a.id);
  const detail=html(activityUrl(a));
  assert.ok(detail.includes('href="'+executionUrl(a)+'"'),a.id);
  assert.ok(!/<iframe\b/i.test(detail),'No embedded activity runtime');
}
assert.equal((explore.match(/<article\b[^>]*class="labs-card/g)||[]).length,published.length);
console.log('PASS: pinned snapshot, 3 negative schema cases, '+published.length+'/'+published.length+' local detail routes and isolated origin links, '+topics.length+' topics, '+courses.length+' courses.');
