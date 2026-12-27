import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  DEFAULT_WORKSPACE_LANGUAGE,
  STARTER_CODE,
  canLoadSubmissionIntoEditor,
  clearDraft,
  getDraftStorageKey,
  getLanguagePreferenceKey,
  getWorkspaceProblemStatus,
  loadDraft,
  loadPreferredLanguage,
  normalizeWorkspaceLanguage,
  resolveWorkspaceProblemList,
  saveDraft,
  savePreferredLanguage
} from '../src/utils/workspaceStorage.js';

function createMemoryStorage({ throwOnSet = false, throwOnGet = false, throwOnRemove = false } = {}) {
  const map = new Map();
  return {
    getItem(key) {
      if (throwOnGet) throw new Error('Storage read failed');
      return map.has(key) ? map.get(key) : null;
    },
    setItem(key, value) {
      if (throwOnSet) throw new Error('Quota exceeded');
      map.set(key, String(value));
    },
    removeItem(key) {
      if (throwOnRemove) throw new Error('Storage remove failed');
      map.delete(key);
    },
    keys() {
      return Array.from(map.keys());
    }
  };
}

describe('Coding Workspace Storage & UX Helpers', () => {
  it('normalizes supported workspace languages and rejects unknown values', () => {
    assert.equal(normalizeWorkspaceLanguage('Java'), 'java');
    assert.equal(normalizeWorkspaceLanguage('  python  '), 'python');
    assert.equal(normalizeWorkspaceLanguage('JavaScript'), 'javascript');
    assert.equal(normalizeWorkspaceLanguage('cpp'), 'cpp');
    assert.equal(normalizeWorkspaceLanguage('c'), 'c');
    assert.equal(normalizeWorkspaceLanguage('ruby'), '');
    assert.equal(normalizeWorkspaceLanguage(null), '');
  });

  it('persists and restores drafts strictly per student, problem, and language with honest save result', () => {
    const storage = createMemoryStorage();
    assert.equal(getDraftStorageKey(7, 11, 'Java'), 'cc:draft:u7:p11:java');
    assert.equal(loadDraft(7, 11, 'java', storage), null);

    assert.equal(saveDraft(7, 11, 'java', 'class Solution {}', storage), true);
    assert.equal(saveDraft(7, 11, 'python', 'print(1)', storage), true);
    assert.equal(saveDraft(8, 11, 'java', '// other student', storage), true);

    assert.equal(loadDraft(7, 11, 'java', storage), 'class Solution {}');
    assert.equal(loadDraft(7, 11, 'python', storage), 'print(1)');
    assert.equal(loadDraft(8, 11, 'java', storage), '// other student');
    assert.equal(loadDraft(7, 12, 'java', storage), null);

    // Empty string drafts remain distinct from missing drafts.
    assert.equal(saveDraft(7, 11, 'java', '', storage), true);
    assert.equal(loadDraft(7, 11, 'java', storage), '');

    // Failed storage writes must return false so the UI never displays "Saved".
    const failing = createMemoryStorage({ throwOnSet: true, throwOnGet: true });
    assert.equal(saveDraft(7, 11, 'java', 'code', failing), false);
    assert.equal(loadDraft(7, 11, 'java', failing), null);
  });

  it('remembers last-selected language per student without touching auth keys', () => {
    const storage = createMemoryStorage();
    assert.equal(getLanguagePreferenceKey(7), 'cc:pref:u7:lang');
    assert.equal(loadPreferredLanguage(7, storage), DEFAULT_WORKSPACE_LANGUAGE);

    assert.equal(savePreferredLanguage(7, 'JavaScript', storage), true);
    assert.equal(savePreferredLanguage(8, 'python', storage), true);
    assert.equal(savePreferredLanguage(7, 'kotlin', storage), false);

    assert.equal(loadPreferredLanguage(7, storage), 'javascript');
    assert.equal(loadPreferredLanguage(8, storage), 'python');
    assert.deepEqual(storage.keys(), ['cc:pref:u7:lang', 'cc:pref:u8:lang']);

    const failing = createMemoryStorage({ throwOnSet: true, throwOnGet: true });
    assert.equal(savePreferredLanguage(7, 'python', failing), false);
    assert.equal(loadPreferredLanguage(7, failing), DEFAULT_WORKSPACE_LANGUAGE);
  });

  it('provides a valid Node.js stdin-reading JavaScript starter template', () => {
    assert.match(STARTER_CODE.javascript, /require\('fs'\)/);
    assert.match(STARTER_CODE.javascript, /fs\.readFileSync\(0,\s*'utf8'\)/);
    assert.match(STARTER_CODE.javascript, /solve\(input\)/);
  });

  it('derives Solved / Attempted / New status from already-loaded problem submissions', () => {
    assert.equal(getWorkspaceProblemStatus([], false, ''), null);
    assert.equal(getWorkspaceProblemStatus([{ status: 'ACCEPTED' }], true, 'Network error'), null);
    assert.equal(getWorkspaceProblemStatus([], true, '').key, 'NEW');
    assert.equal(getWorkspaceProblemStatus([{ status: 'WRONG_ANSWER' }], true, '').key, 'ATTEMPTED');
    assert.equal(
      getWorkspaceProblemStatus(
        [{ status: 'WRONG_ANSWER' }, { status: 'ACCEPTED' }],
        true,
        ''
      ).key,
      'SOLVED'
    );
  });

  it('validates safely whether a previous submission can load into the active editor', () => {
    assert.equal(
      canLoadSubmissionIntoEditor(
        { id: 10, problemId: 11, language: 'Python', sourceCode: 'print(42)' },
        '11'
      ),
      true
    );
    assert.equal(
      canLoadSubmissionIntoEditor(
        { id: 10, problemId: 13, language: 'java', sourceCode: 'class Solution {}' },
        11
      ),
      false
    );
    assert.equal(
      canLoadSubmissionIntoEditor(
        { id: 10, problemId: 11, language: 'rust', sourceCode: 'fn main() {}' },
        11
      ),
      false
    );
    assert.equal(
      canLoadSubmissionIntoEditor(
        { id: 10, problemId: 11, language: 'java', sourceCode: null },
        11
      ),
      false
    );
  });

  it('uses the filtered catalog list for Prev/Next navigation when active', () => {
    const all = [{ id: 1 }, { id: 2 }, { id: 3 }, { id: 4 }];
    const filtered = [{ id: 2 }, { id: 4 }];

    assert.equal(resolveWorkspaceProblemList(all, filtered, '2', false), null);
    assert.deepEqual(resolveWorkspaceProblemList(all, filtered, '2', true), filtered);
    assert.deepEqual(resolveWorkspaceProblemList(all, filtered, '3', true), all);
  });

  it('clears only the targeted draft on reset and reports honest removal status', () => {
    const storage = createMemoryStorage();
    saveDraft(7, 3, 'javascript', 'console.log(1);', storage);
    saveDraft(7, 3, 'java', 'class Solution {}', storage);
    saveDraft(8, 3, 'javascript', '// other student', storage);
    savePreferredLanguage(7, 'javascript', storage);

    assert.equal(clearDraft(7, 3, 'javascript', storage), true);
    assert.equal(loadDraft(7, 3, 'javascript', storage), null);
    assert.equal(loadDraft(7, 3, 'java', storage), 'class Solution {}');
    assert.equal(loadDraft(8, 3, 'javascript', storage), '// other student');
    assert.equal(loadPreferredLanguage(7, storage), 'javascript');

    // Removing a missing draft is still a clean success.
    assert.equal(clearDraft(7, 99, 'python', storage), true);

    // Storage removal failure returns false so the UI never pretends reset persisted.
    const failing = createMemoryStorage({ throwOnRemove: true });
    assert.equal(clearDraft(7, 3, 'javascript', failing), false);
    assert.equal(clearDraft(7, 3, 'javascript', null), false);
  });
});
