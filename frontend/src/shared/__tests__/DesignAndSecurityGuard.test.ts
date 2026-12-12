import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { describe, expect, it } from 'vitest';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const FRONTEND_ROOT = path.resolve(__dirname, '../../..');
const SRC_ROOT = path.join(FRONTEND_ROOT, 'src');

function collectSourceFiles(dir: string): string[] {
  const results: string[] = [];
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const fullPath = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      if (entry.name === '__tests__' || entry.name === 'node_modules' || entry.name === 'dist') {
        continue;
      }
      results.push(...collectSourceFiles(fullPath));
    } else if (/\.(ts|tsx|css|html)$/.test(entry.name)) {
      results.push(fullPath);
    }
  }
  return results;
}

describe('DESIGN.md & OWASP Frontend Static Guard (T071)', () => {
  const files = [...collectSourceFiles(SRC_ROOT), path.join(FRONTEND_ROOT, 'index.html')];

  it('forbids violet/lavender hues (OKLCH 270°-330°, Tailwind purple/violet/indigo/fuchsia, violet hex)', () => {
    const tailwindViolet = /\b(purple|violet|indigo|fuchsia)-\d{2,3}\b/gi;
    const oklchViolet = /oklch\([^)]*\b(2[7-9]\d|3[0-2]\d|330)(\.\d+)?\s*\)/gi;
    const violetHex = /#(8b5cf6|7c3aed|a855f7|9333ea|6366f1|4f46e5|c084fc|3a3446|3a3644|27242f)\b/gi;

    const offenders: string[] = [];
    for (const file of files) {
      const content = fs.readFileSync(file, 'utf8');
      if (tailwindViolet.test(content) || oklchViolet.test(content) || violetHex.test(content)) {
        offenders.push(path.relative(FRONTEND_ROOT, file));
      }
    }
    expect(offenders).toEqual([]);
  });

  it('forbids dangerouslySetInnerHTML and raw innerHTML assignments (G4/G6)', () => {
    const offenders: string[] = [];
    for (const file of files) {
      const content = fs.readFileSync(file, 'utf8');
      if (/dangerouslySetInnerHTML|\.innerHTML\s*=/.test(content)) {
        offenders.push(path.relative(FRONTEND_ROOT, file));
      }
    }
    expect(offenders).toEqual([]);
  });

  it('forbids GSAP, @hugeicons/*, and Three.js leaks across source and package.json', () => {
    const offenders: string[] = [];
    for (const file of files) {
      const content = fs.readFileSync(file, 'utf8');
      if (/from\s+['"](gsap|@hugeicons|three)/i.test(content)) {
        offenders.push(path.relative(FRONTEND_ROOT, file));
      }
    }
    expect(offenders).toEqual([]);

    const pkg = JSON.parse(
      fs.readFileSync(path.join(FRONTEND_ROOT, 'package.json'), 'utf8'),
    ) as { dependencies?: Record<string, string>; devDependencies?: Record<string, string> };
    const allDeps = [
      ...Object.keys(pkg.dependencies ?? {}),
      ...Object.keys(pkg.devDependencies ?? {}),
    ];
    expect(allDeps.filter((dep) => /^(gsap|@hugeicons\/|three$)/.test(dep))).toEqual([]);
  });

  it('forbids Google Fonts CDN links (self-hosted fonts only for strict CSP)', () => {
    const offenders: string[] = [];
    for (const file of files) {
      const content = fs.readFileSync(file, 'utf8');
      if (/fonts\.(googleapis|gstatic)\.com/i.test(content)) {
        offenders.push(path.relative(FRONTEND_ROOT, file));
      }
    }
    expect(offenders).toEqual([]);
  });

  it('forbids emojis or Unicode UI glyphs as icons (lucide-react exclusively)', () => {
    const iconGlyphPattern = /[★☆👁☀🌙▾▴▸◂🚀🔥📈📉⚠️✅❌🔔📰💎🪙]/u;
    const offenders: string[] = [];
    for (const file of files) {
      if (file.endsWith('.css')) continue;
      const content = fs.readFileSync(file, 'utf8');
      if (iconGlyphPattern.test(content)) {
        offenders.push(path.relative(FRONTEND_ROOT, file));
      }
    }
    expect(offenders).toEqual([]);
  });

  it('forbids secrets in VITE_* environment variables', () => {
    const secretVitePattern = /VITE_[A-Z0-9_]*(SECRET|KEY|TOKEN|PASSWORD|PRIVATE)/g;
    const offenders: string[] = [];
    for (const file of files) {
      const content = fs.readFileSync(file, 'utf8');
      if (secretVitePattern.test(content)) {
        offenders.push(path.relative(FRONTEND_ROOT, file));
      }
    }
    expect(offenders).toEqual([]);
  });

  it('forbids backdrop-blur glassmorphism and border-l-4 on rounded boxes (anti-slop)', () => {
    const offenders: string[] = [];
    for (const file of files) {
      const content = fs.readFileSync(file, 'utf8');
      if (/backdrop-blur|border-l-4/.test(content)) {
        offenders.push(path.relative(FRONTEND_ROOT, file));
      }
    }
    expect(offenders).toEqual([]);
  });

  it('enforces curated transitions.dev (20 slugs, zero banned) and BlurText useReducedMotion()', () => {
    const motionDir = path.join(SRC_ROOT, 'shared', 'motion');
    const motionMdFiles = fs.readdirSync(motionDir).filter((f) => f.endsWith('.md'));
    expect(motionMdFiles).toHaveLength(20);
    expect(motionMdFiles).not.toContain('card-tilt.md');
    expect(motionMdFiles).not.toContain('like-button.md');
    expect(motionMdFiles).not.toContain('avatar-group-hover.md');

    const blurText = fs.readFileSync(
      path.join(SRC_ROOT, 'shared', 'components', 'reactbits', 'BlurText.tsx'),
      'utf8',
    );
    expect(blurText).toContain('useReducedMotion');
  });
});
