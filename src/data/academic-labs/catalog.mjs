import catalog from './catalog.json' with { type: 'json' };
import source from './source.json' with { type: 'json' };

const unique = (values, label) => {
  if (new Set(values).size !== values.length) throw new Error('Duplicate ' + label);
};
export function validateCatalog(data) {
  if (data.schemaVersion !== 2 || !Array.isArray(data.topics) ||
      !Array.isArray(data.courses) || !Array.isArray(data.activities)) throw new Error('Invalid catalog schema');
  unique(data.topics.map(t => t.id), 'topic');
  unique(data.courses.map(c => c.code), 'course');
  unique(data.activities.map(a => a.id), 'activity');
  unique(data.activities.map(a => a.path), 'path');
  const topics = new Set(data.topics.map(t => t.id));
  const courses = new Set(data.courses.map(c => c.code));
  for (const a of data.activities) {
    if (!/^[a-z0-9]+(?:-[a-z0-9]+)*$/.test(a.id) ||
        a.path !== '/activities/' + a.id + '/' ||
        typeof a.title !== 'string' || !a.title.trim() ||
        typeof a.description !== 'string' ||
        !Array.isArray(a.topicIds) || !a.topicIds.length || !a.topicIds.every(id => topics.has(id)) ||
        !Array.isArray(a.courseCodes) || !a.courseCodes.every(id => courses.has(id)) ||
        !Array.isArray(a.learningObjectives) || !a.learningObjectives.every(o => typeof o === 'string') ||
        typeof a.version !== 'string' || typeof a.status !== 'string') {
      throw new Error('Invalid activity: ' + a.id);
    }
  }
  return data;
}
validateCatalog(catalog);
if (source.executionOrigin !== 'https://academic-labs.adumun.cl') throw new Error('Unexpected execution origin');
export const topics = catalog.topics;
export const courses = catalog.courses;
export const published = catalog.activities.filter(a => a.status === 'published');
export const origin = source.executionOrigin;
export const topicById = new Map(topics.map(t => [t.id, t]));
export const courseByCode = new Map(courses.map(c => [c.code, c]));
export const normalize = value => String(value ?? '').toLocaleLowerCase('es').normalize('NFD').replace(/\p{Diacritic}/gu, '');
export function searchText(a) {
  return normalize([a.title, a.description,
    ...a.topicIds.flatMap(id => { const t = topicById.get(id); return [t.name, t.area, t.description]; }),
    ...a.courseCodes.flatMap(id => { const c = courseByCode.get(id); return [c.code, c.name]; }),
    ...a.learningObjectives, ...(a.tags ?? [])].join(' '));
}
export function activityUrl(a) { return '/labs/activities/' + a.id + '/'; }
export function executionUrl(a) { return origin + a.path; }
