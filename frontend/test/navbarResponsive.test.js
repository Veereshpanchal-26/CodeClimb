import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { describe, it } from 'node:test';

const appCssPath = path.resolve('src/App.css');
const navbarPath = path.resolve('src/components/Navbar.jsx');

describe('Minimal Responsive Navbar Regression', () => {
  it('keeps only logo, Home, and role-appropriate account actions (no feature links in top navbar)', () => {
    const jsx = fs.readFileSync(navbarPath, 'utf8');

    // Removed feature links must NOT appear in the top navbar
    for (const removed of ['Roadmap', 'Leaderboard', 'Notes', 'Badges', 'Bookmarks']) {
      assert.equal(
        jsx.includes(`>${removed}<`),
        false,
        `Did not expect feature link '${removed}' inside the minimal top navbar`
      );
    }
    assert.equal(jsx.includes("handleNavigate('contests')"), false);

    // Required minimal items preserved for Guest, Student, and Admin
    assert.ok(jsx.includes('CodeClimbLogo'), 'Expected custom CodeClimbLogo component');
    assert.match(jsx, /handleNavigate\('home'\)/, 'Expected Home navigation');
    assert.match(jsx, /handleNavigate\('login'\)/, 'Expected Guest Login');
    assert.match(jsx, /handleNavigate\('register'\)/, 'Expected Guest Register');
    assert.match(jsx, /handleNavigate\('profile'\)/, 'Expected Profile action');
    assert.match(jsx, /handleNavigate\('admin'\)/, 'Expected Admin Portal preservation');
    assert.ok(jsx.includes('handleLogout'), 'Expected Logout handler');
  });

  it('activates mobile hamburger menu cleanly at 768px and keeps desktop items non-wrapping', () => {
    const css = fs.readFileSync(appCssPath, 'utf8');
    const bpMatch = css.match(/@media\s*\(max-width:\s*(\d+)px\)\s*\{[^}]*\.navbar-actions\s*\{[^}]*display:\s*none;/s);
    assert.ok(bpMatch, 'Expected max-width media query hiding .navbar-actions');
    assert.equal(Number(bpMatch[1]), 768);
    assert.match(css, /\.navbar-actions\s+\.btn-sm\s*\{[^}]*white-space:\s*nowrap;/s);
    assert.match(css, /\.navbar-brand\s*\{[^}]*flex-shrink:\s*0;/s);
  });
});
