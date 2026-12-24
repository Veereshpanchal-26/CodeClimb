/**
 * Hero Component
 * 
 * Demonstrates:
 * 1. Semantic HTML layout
 * 2. Static code preview directs students to choose a language only in the coding workspace.
 */
function Hero({ onGetStarted, onBrowseProblems }) {
  const languageSamples = {
    java: {
      name: 'Java',
      file: 'ClimbRunner.java',
      icon: '☕',
      code: `// CodeClimb: Find Duplicate ID
public class ClimbRunner {
    public int findDuplicate(int[] userIds) {
        Set<Integer> seen = new HashSet<>();
        for (int id : userIds) {
            if (!seen.add(id)) {
                return id; // Duplicate detected
            }
        }
        return -1;
    }
}`
    },
    python: {
      name: 'Python 3',
      file: 'climb_runner.py',
      icon: '🐍',
      code: `# CodeClimb: Find Duplicate ID
def find_duplicate(user_ids: list[int]) -> int:
    seen = set()
    for user_id in user_ids:
        if user_id in seen:
            return user_id  # Duplicate detected
        seen.add(user_id)
    return -1`
    },
    c: {
      name: 'C',
      file: 'climb_runner.c',
      icon: '⚙️',
      code: `// CodeClimb: Find Duplicate ID
#include <stdbool.h>

int findDuplicate(int* userIds, int size) {
    bool seen[100000] = {false};
    for (int i = 0; i < size; i++) {
        if (seen[userIds[i]]) return userIds[i];
        seen[userIds[i]] = true;
    }
    return -1;
}`
    },
    cpp: {
      name: 'C++',
      file: 'climb_runner.cpp',
      icon: '⚡',
      code: `// CodeClimb: Find Duplicate ID
#include <unordered_set>
#include <vector>

int findDuplicate(const std::vector<int>& userIds) {
    std::unordered_set<int> seen;
    for (int id : userIds) {
        if (!seen.insert(id).second) return id;
    }
    return -1;
}`
    },
    javascript: {
      name: 'JavaScript',
      file: 'climbRunner.js',
      icon: '🟨',
      code: `// CodeClimb: Find Duplicate ID
function findDuplicate(userIds) {
  const seen = new Set();
  for (const id of userIds) {
    if (seen.has(id)) {
      return id; // Duplicate detected
    }
    seen.add(id);
  }
  return -1;
}`
    },
    csharp: {
      name: 'C#',
      file: 'ClimbRunner.cs',
      icon: '🔷',
      code: `// CodeClimb: Find Duplicate ID
using System.Collections.Generic;

public class ClimbRunner {
    public int FindDuplicate(int[] userIds) {
        var seen = new HashSet<int>();
        foreach (int id in userIds) {
            if (!seen.Add(id)) return id;
        }
        return -1;
    }
}`
    },
    php: {
      name: 'PHP',
      file: 'climb_runner.php',
      icon: '🐘',
      code: `<?php
// CodeClimb: Find Duplicate ID
function findDuplicate(array $userIds): int {
    $seen = [];
    foreach ($userIds as $id) {
        if (isset($seen[$id])) return $id;
        $seen[$id] = true;
    }
    return -1;
}`
    },
    go: {
      name: 'Go',
      file: 'climb_runner.go',
      icon: '🔵',
      code: `// CodeClimb: Find Duplicate ID
package main

func findDuplicate(userIds []int) int {
    seen := make(map[int]bool)
    for _, id := range userIds {
        if seen[id] { return id }
        seen[id] = true
    }
    return -1;
}`
    },
    kotlin: {
      name: 'Kotlin',
      file: 'ClimbRunner.kt',
      icon: '🟣',
      code: `// CodeClimb: Find Duplicate ID
class ClimbRunner {
    fun findDuplicate(userIds: IntArray): Int {
        val seen = hashSetOf<Int>()
        for (id in userIds) {
            if (!seen.add(id)) return id
        }
        return -1
    }
}`
    },
    ruby: {
      name: 'Ruby',
      file: 'climb_runner.rb',
      icon: '💎',
      code: `# CodeClimb: Find Duplicate ID
require 'set'

def find_duplicate(user_ids)
  seen = Set.new
  user_ids.each do |id|
    return id unless seen.add?(id)
  end
  -1
end`
    }
  };

  const currentSample = languageSamples.java;
  const lineCount = currentSample.code.split('\n').length;

  return (
    <section className="hero-section">
      <div className="hero-grid">
        {/* Left Column: Headline and Call-to-Actions */}
        <div className="hero-content">
          <div className="hero-pill">
            <span className="pill-dot"></span>
            <span>One Platform. Every Language. Unlimited Possibilities.</span>
          </div>

          <h1 className="hero-title">
            Master Programming by <span className="text-gradient">Building &amp; Competing</span>
          </h1>

          <p className="hero-description">
            Improve your programming skills through interactive coding challenges,
            problem-solving practice, debugging exercises and competitive coding battles.
          </p>

          <div className="hero-cta-group">
            <button 
              type="button" 
              className="btn btn-primary btn-lg" 
              onClick={() => onGetStarted('register')}
            >
              Start Coding Free
              <span className="btn-icon">→</span>
            </button>
            <a 
              href="#problems" 
              className="btn btn-secondary btn-lg"
              onClick={(e) => {
                if (onBrowseProblems) {
                  e.preventDefault();
                  onBrowseProblems();
                }
              }}
            >
              Browse Challenges
            </a>
          </div>

          <div className="hero-perks">
            <div className="perk-item">
              <span className="perk-check">✓</span> Instant Code Feedback
            </div>
            <div className="perk-item">
              <span className="perk-check">✓</span> Multi-Language Support
            </div>
            <div className="perk-item">
              <span className="perk-check">✓</span> Zero Setup Required
            </div>
          </div>
        </div>

        {/* Right Column: Multi-Language Simulated CodeClimb IDE Window */}
        <div className="hero-preview">
          <div className="ide-window">
            <div className="ide-header">
              <div className="window-controls">
                <span className="dot dot-red"></span>
                <span className="dot dot-yellow"></span>
                <span className="dot dot-green"></span>
              </div>

              <div className="ide-preview-label">
                <span className="ide-preview-indicator"></span>
                CODE PREVIEW
              </div>

              {/* File Tab */}
              <div className="ide-tabs">
                <div className="ide-tab active">
                  <span className="tab-icon">{currentSample.icon}</span>
                  <span>{currentSample.file}</span>
                </div>
              </div>
            </div>

            <div className="ide-editor">
              <div className="line-numbers">
                {Array.from({ length: Math.max(lineCount, 8) }, (_, i) => (
                  <span key={i + 1}>{i + 1}</span>
                ))}
              </div>
              <pre className="code-content">
                <code>{currentSample.code}</code>
              </pre>
            </div>

            {/* Illustrative code preview footer */}
            <div className="ide-footer">
              <div className="test-status">
                <span className="status-badge success">PROBLEM WORKSPACE PREVIEW</span>
                <span className="status-metric">A glimpse of the coding workspace</span>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}

export default Hero;
