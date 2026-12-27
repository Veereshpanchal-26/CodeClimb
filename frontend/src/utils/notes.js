/**
 * Pure utilities for private per-student problem notes.
 */

export const MAX_NOTE_LENGTH = 20000;

export function validateNoteContent(content) {
  if (typeof content !== 'string') {
    return { valid: false, error: 'Note content is required.' };
  }
  if (!content.trim()) {
    return { valid: false, error: 'Note content cannot be empty.' };
  }
  if (content.length > MAX_NOTE_LENGTH) {
    return { valid: false, error: `Note content must not exceed ${MAX_NOTE_LENGTH.toLocaleString()} characters.` };
  }
  return { valid: true, error: '' };
}

export function filterNotes(notes, query = '') {
  if (!Array.isArray(notes)) return [];
  const raw = String(query || '').trim().toLowerCase();
  if (!raw) return notes;
  const idQuery = raw.startsWith('#') ? raw.slice(1).trim() : raw;
  const isNumeric = /^\d+$/.test(idQuery);

  return notes.filter((note) => {
    const title = String(note?.problemTitle || '').toLowerCase();
    const topic = String(note?.topic || '').toLowerCase();
    const content = String(note?.content || '').toLowerCase();
    const problemId = String(note?.problemId ?? '');
    return title.includes(raw)
      || topic.includes(raw)
      || content.includes(raw)
      || (isNumeric && problemId === idQuery);
  });
}

export function upsertNoteInList(notes, savedNote) {
  const list = Array.isArray(notes) ? notes : [];
  if (!savedNote || savedNote.problemId == null) return list;
  const targetId = Number(savedNote.problemId);
  const rest = list.filter((item) => Number(item?.problemId) !== targetId);
  return [savedNote, ...rest];
}

export function removeNoteFromList(notes, problemId) {
  const list = Array.isArray(notes) ? notes : [];
  const targetId = Number(problemId);
  return list.filter((item) => Number(item?.problemId) !== targetId);
}

export function formatNoteTimestamp(value) {
  if (!value) return '';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '';
  return new Intl.DateTimeFormat(undefined, {
    dateStyle: 'medium',
    timeStyle: 'short'
  }).format(date);
}
