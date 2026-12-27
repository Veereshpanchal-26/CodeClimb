import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  MAX_NOTE_LENGTH,
  filterNotes,
  formatNoteTimestamp,
  removeNoteFromList,
  upsertNoteInList,
  validateNoteContent
} from '../src/utils/notes.js';
import {
  deleteStudentNote,
  getStudentNote,
  getStudentNotes,
  saveStudentNote
} from '../src/services/api.js';
import { createRequestCache } from '../src/utils/requestCache.js';

describe('Personal Notes Utilities & API Helpers', () => {
  const sampleNotes = [
    {
      problemId: 11,
      problemTitle: 'Two Sum',
      topic: 'Hashing',
      content: 'Use a HashMap to store value -> index for O(n) lookup.',
      updatedAt: '2026-12-27T23:00:00'
    },
    {
      problemId: 13,
      problemTitle: 'Maximum Subarray Sum',
      topic: 'Arrays',
      content: 'Kadane algorithm; watch out for all-negative arrays and 64-bit long sums.',
      updatedAt: '2026-12-27T22:00:00'
    }
  ];

  it('validates note content boundaries safely', () => {
    assert.equal(validateNoteContent(null).valid, false);
    assert.equal(validateNoteContent('   \n\t ').valid, false);
    assert.equal(validateNoteContent('a'.repeat(MAX_NOTE_LENGTH)).valid, true);
    assert.equal(validateNoteContent('a'.repeat(MAX_NOTE_LENGTH + 1)).valid, false);
    assert.equal(validateNoteContent('Edge case: empty input').valid, true);
  });

  it('filters notes case-insensitively by title, #ID, topic, and note text', () => {
    assert.equal(filterNotes(sampleNotes, '').length, 2);
    assert.deepEqual(filterNotes(sampleNotes, '#11').map((n) => n.problemId), [11]);
    assert.deepEqual(filterNotes(sampleNotes, 'hAsHiNg').map((n) => n.problemId), [11]);
    assert.deepEqual(filterNotes(sampleNotes, 'kadane').map((n) => n.problemId), [13]);
    assert.deepEqual(filterNotes(sampleNotes, 'nonexistent'), []);
  });

  it('upserts and removes notes without mutating input array', () => {
    const originalIds = sampleNotes.map((n) => n.problemId);
    const updated = upsertNoteInList(sampleNotes, {
      problemId: 13,
      problemTitle: 'Maximum Subarray Sum',
      content: 'Updated note'
    });
    assert.deepEqual(updated.map((n) => n.problemId), [13, 11]);
    assert.equal(updated[0].content, 'Updated note');
    assert.deepEqual(sampleNotes.map((n) => n.problemId), originalIds);

    const removed = removeNoteFromList(updated, 11);
    assert.deepEqual(removed.map((n) => n.problemId), [13]);
  });

  it('formats note timestamps safely', () => {
    assert.equal(formatNoteTimestamp(''), '');
    assert.equal(formatNoteTimestamp('bad-date'), '');
    assert.ok(formatNoteTimestamp('2026-12-27T23:00:00').length > 0);
  });

  it('dispatches exact REST endpoints and enforces session-isolated caching', async () => {
    const calls = [];
    const authFetch = async (endpoint, options) => {
      calls.push({ endpoint, method: options?.method, body: options?.body });
      return null;
    };

    await getStudentNotes(authFetch);
    await getStudentNote(authFetch, 11);
    await saveStudentNote(authFetch, 11, 'Keep practicing.');
    await deleteStudentNote(authFetch, 11);

    assert.deepEqual(calls, [
      { endpoint: '/api/student/notes', method: 'GET', body: undefined },
      { endpoint: '/api/student/notes/11', method: 'GET', body: undefined },
      { endpoint: '/api/student/notes/11', method: 'PUT', body: JSON.stringify({ content: 'Keep practicing.' }) },
      { endpoint: '/api/student/notes/11', method: 'DELETE', body: undefined }
    ]);

    const cache = createRequestCache();
    let hits = 0;
    await cache.getOrFetch('1:1', 'note:11', async () => {
      hits += 1;
      return { problemId: 11, content: 'Alice secret note' };
    });
    cache.clearAll();
    const bobNote = await cache.getOrFetch('2:2', 'note:11', async () => {
      hits += 1;
      return null;
    });
    assert.equal(hits, 2);
    assert.equal(bobNote, null);
  });
});
