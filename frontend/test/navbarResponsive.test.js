import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { describe, it } from 'node:test';

const appCssPath = path.resolve('src/App.css');
const navbarPath = path.resolve('src/components/Navbar.jsx');

describe('Responsive Desktop Navbar Regression', () => {
  it('switches to hamburger menu at 1120px so 769px-1120px viewports never crowd or overflow', () => {
    const css = fs.readFileSync(appCssPath, 'utf8');

    const bpMatch = css.match(/@media\s*\(max-width:\s*(\d+)px\)\s*\{[^}]*\.navbar-actions\s*\{[^}]*display:\s*none;/s);
    assert.ok(bpMatch, 'Expected a max-width media query hiding .navbar-actions');
    const breakpoint = Number(bpMatch[1]);
    assert.ok(breakpoint >= 1080 && breakpoint <= 1180, `Expected breakpoint between 1080px and 1180px, got ${breakpoint}px`);

    const mobileBlock = css.slice(bpMatch.index, bpMatch.index + 320);
    assert.match(mobileBlock, /\.mobile-toggle\s*\{[^}]*display:\s*flex;/s);
    assert.match(mobileBlock, /\.mobile-menu\s*\{[^}]*display:\s*flex;/s);
  });

  it('keeps desktop navbar items compact and non-wrapping without hiding any links', () => {
    const css = fs.readFileSync(appCssPath, 'utf8');
    assert.match(css, /\.navbar-actions\s*\{[^}]*min-width:\s*0;/s);
    assert.match(css, /\.navbar-actions\s+\.btn-sm\s*\{[^}]*white-space:\s*nowrap;/s);
    assert.match(css, /\.navbar-brand\s*\{[^}]*flex-shrink:\s*0;/s);
    assert.match(css, /\.user-chip-name\s*\{[^}]*text-overflow:\s*ellipsis;/s);
  });

  it('preserves all student and admin navigation items in both desktop and mobile menus', () => {
    const jsx = fs.readFileSync(navbarPath, 'utf8');
    const requiredTargets = [
      'contests',
      'roadmap',
      'leaderboard',
      'notes',
      'achievements',
      'bookmarks',
      'dashboard',
      'admin',
      'admin-contests',
      'profile'
    ];
    for (const target of requiredTargets) {
      if (target === 'profile') {
        assert.match(jsx, /onAuthClick\(isAdmin \? 'admin' : 'profile'\)/, 'Expected desktop profile/admin chip link');
        assert.match(jsx, /onAuthClick\('profile'\)/, 'Expected mobile profile link');
        continue;
      }
      const occurrences = (jsx.match(new RegExp(`onAuthClick\\(['"]${target}['"]\\)`, 'g')) || []).length;
      assert.ok(
        occurrences >= 2,
        `Expected '${target}' to appear in both desktop and mobile menus, found ${occurrences}`
      );
    }
    assert.ok(jsx.includes('handleLogout'), 'Expected logout handler preserved');
  });
});
