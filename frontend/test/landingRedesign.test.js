import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { describe, it } from 'node:test';
import { LANDING_FEATURES } from '../src/utils/landingFeatures.js';

describe('Landing Page Redesign & Student Dashboard Feature Hub', () => {
  it('defines all eight individual feature cards with unique routes and existing views', () => {
    assert.equal(LANDING_FEATURES.length, 8);
    const titles = LANDING_FEATURES.map((f) => f.title);
    assert.deepEqual(titles, [
      'Practice Problems',
      'Bookmarked Problems',
      'DSA Learning Roadmap',
      'Coding Activity Calendar',
      'Student Leaderboard',
      'Personal Notes',
      'Achievements & Badges',
      'Coding Contests'
    ]);
    const views = LANDING_FEATURES.map((f) => f.view);
    assert.deepEqual(views, [
      'problems',
      'bookmarks',
      'roadmap',
      'dashboard',
      'leaderboard',
      'notes',
      'achievements',
      'contests'
    ]);
    for (const f of LANDING_FEATURES) {
      assert.ok(f.icon && f.description && f.route.startsWith('/'));
    }
  });

  it('uses the required hero headline, animated mountain island, and removes the old code-editor preview', () => {
    const hero = fs.readFileSync(path.resolve('src/components/Hero.jsx'), 'utf8');
    assert.ok(hero.includes('Level Up Your'));
    assert.ok(hero.includes('Coding Journey.'));
    assert.ok(hero.includes('MountainIslandHero'));
    assert.equal(hero.includes('ide-window'), false);
    assert.equal(hero.includes('ClimbRunner.java'), false);
  });

  it('includes prefers-reduced-motion fallback, mobile simplification, and custom SVG favicon', () => {
    const css = fs.readFileSync(path.resolve('src/App.css'), 'utf8');
    assert.match(css, /@media\s*\(prefers-reduced-motion:\s*reduce\)/);
    assert.match(css, /islandFloat/);
    assert.match(css, /cubeSpin/);
    assert.match(css, /pathClimb/);
    assert.match(css, /@media\s*\(max-width:\s*640px\)/);

    const favicon = fs.readFileSync(path.resolve('public/favicon.svg'), 'utf8');
    assert.ok(favicon.includes('<svg'));
    assert.ok(favicon.includes('CodeClimb'));
  });

  it('keeps public landing page focused (no 8 feature cards) and renders them exclusively inside StudentRoute-guarded Dashboard', () => {
    const app = fs.readFileSync(path.resolve('src/App.jsx'), 'utf8');
    const homeStart = app.indexOf("currentView === 'home'");
    const homeEnd = app.indexOf("currentView === 'login'");
    const homeBlock = app.slice(homeStart, homeEnd);

    assert.equal(homeBlock.includes('<Features'), false, 'Public landing page must not render the 8 feature cards');

    const heroIdx = homeBlock.indexOf('<Hero');
    const howIdx = homeBlock.indexOf('<HowItWorksSection');
    const langIdx = homeBlock.indexOf('<LanguagesSection');
    const techIdx = homeBlock.indexOf('<TechStackSection');
    const ctaIdx = homeBlock.indexOf('<CtaSection');
    assert.ok(heroIdx > 0 && heroIdx < howIdx && howIdx < langIdx && langIdx < techIdx && techIdx < ctaIdx);

    const dashStart = app.indexOf("currentView === 'dashboard'");
    const dashEnd = app.indexOf("currentView === 'profile'");
    const dashBlock = app.slice(dashStart, dashEnd);
    assert.ok(dashBlock.includes('<StudentRoute'), 'Dashboard must be restricted to authenticated students via StudentRoute');
    assert.ok(dashBlock.includes('onRedirectAdmin'), 'Admins must be redirected away from Student Dashboard');

    const dashboardJsx = fs.readFileSync(path.resolve('src/components/Dashboard.jsx'), 'utf8');
    assert.ok(dashboardJsx.includes('<Features variant="dashboard"'), 'Dashboard must reuse Features component for all 8 cards');
    assert.ok(dashboardJsx.includes('id="activity-calendar"'), 'Dashboard must anchor Activity Calendar for card scrolling');

    const pkg = JSON.parse(fs.readFileSync(path.resolve('package.json'), 'utf8'));
    assert.equal(pkg.dependencies.three, undefined);
  });
});
