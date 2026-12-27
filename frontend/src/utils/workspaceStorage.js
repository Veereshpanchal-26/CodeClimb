/**
 * Shared client-side workspace helpers for CodeClimb CodingWorkspace.
 *
 * Stores ONLY non-sensitive student preferences and code drafts:
 * - Drafts: cc:draft:u<studentId>:p<problemId>:<language>
 * - Language preference: cc:pref:u<studentId>:lang
 *
 * NEVER stores JWT tokens, passwords, or authentication credentials.
 */

export const SUPPORTED_WORKSPACE_LANGUAGES = ['java', 'python', 'c', 'cpp', 'javascript'];
export const DEFAULT_WORKSPACE_LANGUAGE = 'java';

export const STARTER_CODE = {
  java: `import java.util.*;

class Solution {
    public static void main(String[] args) {
        // Write your solution here
    }
}`,
  python: `def solve():
    # Write your solution here
    pass


if __name__ == "__main__":
    solve()`,
  c: `#include <stdio.h>

int main(void) {
    /* Write your solution here */
    return 0;
}`,
  cpp: `#include <iostream>
using namespace std;

int main() {
    // Write your solution here
    return 0;
}`,
  javascript: `'use strict';

const fs = require('fs');

function solve(input) {
  // Example: split stdin into lines or whitespace-separated tokens
  // const lines = input.trim() ? input.trim().split(/\\r?\\n/) : [];
  // Write your solution here and print the answer with console.log()
}

const input = fs.readFileSync(0, 'utf8');
solve(input);`
};

const WORKSPACE_STATUS_META = {
  SOLVED: { key: 'SOLVED', label: '✓ Solved', className: 'status-solved' },
  ATTEMPTED: { key: 'ATTEMPTED', label: 'Attempted', className: 'status-attempted' },
  NEW: { key: 'NEW', label: 'New', className: 'status-new' }
};

function resolveStorage(explicitStorage) {
  if (explicitStorage !== undefined) {
    return explicitStorage;
  }
  try {
    return typeof window !== 'undefined' && window.localStorage ? window.localStorage : null;
  } catch {
    return null;
  }
}

/**
 * Normalizes a language identifier to one of the five supported workspace languages.
 * Returns empty string if missing or unsupported.
 */
export function normalizeWorkspaceLanguage(language) {
  if (typeof language !== 'string') return '';
  const normalized = language.trim().toLowerCase();
  return SUPPORTED_WORKSPACE_LANGUAGES.includes(normalized) ? normalized : '';
}

/**
 * Constructs the scoped localStorage key for a student's problem draft.
 * Format: cc:draft:u${studentId}:p${problemId}:${language}
 */
export function getDraftStorageKey(studentId, problemId, language) {
  const sId = studentId != null ? String(studentId) : 'anon';
  const pId = problemId != null ? String(problemId) : 'unknown';
  const lang = normalizeWorkspaceLanguage(language) || DEFAULT_WORKSPACE_LANGUAGE;
  return `cc:draft:u${sId}:p${pId}:${lang}`;
}

/**
 * Constructs the scoped localStorage key for a student's last-selected language.
 * Format: cc:pref:u${studentId}:lang
 */
export function getLanguagePreferenceKey(studentId) {
  const sId = studentId != null ? String(studentId) : 'anon';
  return `cc:pref:u${sId}:lang`;
}

/**
 * Loads a saved code draft from localStorage.
 * Returns the exact draft string if present (even if empty), or null if absent/unavailable.
 */
export function loadDraft(studentId, problemId, language, storage) {
  try {
    const target = resolveStorage(storage);
    if (!target || typeof target.getItem !== 'function') {
      return null;
    }
    const value = target.getItem(getDraftStorageKey(studentId, problemId, language));
    return typeof value === 'string' ? value : null;
  } catch {
    return null;
  }
}

/**
 * Persists a code draft to localStorage.
 * Returns true ONLY after setItem completes without error; returns false otherwise.
 */
export function saveDraft(studentId, problemId, language, sourceCode, storage) {
  try {
    const target = resolveStorage(storage);
    if (!target || typeof target.setItem !== 'function' || typeof sourceCode !== 'string') {
      return false;
    }
    target.setItem(getDraftStorageKey(studentId, problemId, language), sourceCode);
    return true;
  } catch {
    return false;
  }
}

/**
 * Removes a saved code draft from localStorage (used when resetting to starter template).
 * Returns true ONLY after removeItem completes without error; returns false otherwise.
 */
export function clearDraft(studentId, problemId, language, storage) {
  try {
    const target = resolveStorage(storage);
    if (!target || typeof target.removeItem !== 'function') {
      return false;
    }
    target.removeItem(getDraftStorageKey(studentId, problemId, language));
    return true;
  } catch {
    return false;
  }
}

/**
 * Restores a student's last-selected programming language, defaulting to Java.
 */
export function loadPreferredLanguage(studentId, storage) {
  try {
    const target = resolveStorage(storage);
    if (!target || typeof target.getItem !== 'function') {
      return DEFAULT_WORKSPACE_LANGUAGE;
    }
    const stored = target.getItem(getLanguagePreferenceKey(studentId));
    return normalizeWorkspaceLanguage(stored) || DEFAULT_WORKSPACE_LANGUAGE;
  } catch {
    return DEFAULT_WORKSPACE_LANGUAGE;
  }
}

/**
 * Persists a student's last-selected programming language.
 * Returns true only if the language is supported and storage write succeeded.
 */
export function savePreferredLanguage(studentId, language, storage) {
  const normalized = normalizeWorkspaceLanguage(language);
  if (!normalized) {
    return false;
  }
  try {
    const target = resolveStorage(storage);
    if (!target || typeof target.setItem !== 'function') {
      return false;
    }
    target.setItem(getLanguagePreferenceKey(studentId), normalized);
    return true;
  } catch {
    return false;
  }
}

/**
 * Derives the current problem's Solved / Attempted / New badge metadata from
 * already-loaded problem submissions. Returns null while loading or on fetch error.
 */
export function getWorkspaceProblemStatus(problemSubmissions, historyLoaded, historyError) {
  if (!historyLoaded || historyError) {
    return null;
  }
  if (!Array.isArray(problemSubmissions) || problemSubmissions.length === 0) {
    return WORKSPACE_STATUS_META.NEW;
  }
  const hasAccepted = problemSubmissions.some(
    (item) => String(item?.status || '').trim().toUpperCase() === 'ACCEPTED'
  );
  return hasAccepted ? WORKSPACE_STATUS_META.SOLVED : WORKSPACE_STATUS_META.ATTEMPTED;
}

/**
 * Chooses the problem list used for Previous / Next navigation inside CodingWorkspace.
 * Uses the active filtered catalog list when loaded and containing the current problem;
 * falls back to the full loaded list, or null when the catalog has not been loaded.
 */
export function resolveWorkspaceProblemList(allProblems, filteredProblems, problemId, isListLoaded) {
  if (!isListLoaded) {
    return null;
  }
  const numericId = Number(problemId);
  if (
    Array.isArray(filteredProblems)
    && filteredProblems.some((problem) => Number(problem?.id) === numericId)
  ) {
    return filteredProblems;
  }
  return Array.isArray(allProblems) ? allProblems : null;
}

/**
 * Checks whether a submission detail record can be safely loaded into the active editor.
 */
export function canLoadSubmissionIntoEditor(submissionDetails, activeProblemId) {
  if (!submissionDetails || typeof submissionDetails !== 'object') {
    return false;
  }
  if (typeof submissionDetails.sourceCode !== 'string') {
    return false;
  }
  if (!normalizeWorkspaceLanguage(submissionDetails.language)) {
    return false;
  }
  const submissionProblemId = Number(submissionDetails.problemId);
  const currentProblemId = Number(activeProblemId);
  return Number.isInteger(submissionProblemId)
    && submissionProblemId > 0
    && submissionProblemId === currentProblemId;
}
