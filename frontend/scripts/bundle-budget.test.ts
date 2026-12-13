import { execFileSync } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { afterEach, describe, expect, it } from 'vitest';

const folders: string[] = [];
afterEach(() => {
  for (const folder of folders.splice(0)) rmSync(folder, { recursive: true, force: true });
});

/**
 * A dist folder: index.html loading `entry` (and preloading `preload`), and the given files in assets/.
 * Random bytes don't compress, so their size is what counts.
 */
function dist(files: Record<string, number>, entry = 'index-a.js', preload: string[] = []): string {
  const folder = mkdtempSync(join(tmpdir(), 'budget-'));
  folders.push(folder);
  mkdirSync(join(folder, 'assets'));
  for (const [name, size] of Object.entries(files))
    writeFileSync(join(folder, 'assets', name), randomBytes(size));
  const links = preload.map(
    (name) => `<link rel="modulepreload" crossorigin href="/examples/app/assets/${name}">`,
  );
  writeFileSync(
    join(folder, 'index.html'),
    `<html><head><script type="module" crossorigin src="/examples/app/assets/${entry}"></script>${links.join('')}</head></html>`,
  );
  return folder;
}

function run(folder: string): { status: number; output: string } {
  try {
    const output = execFileSync(process.execPath, ['scripts/bundle-budget.ts', folder], {
      encoding: 'utf8',
      stdio: 'pipe',
    });
    return { status: 0, output };
  } catch (error) {
    const failure = error as { status: number; stdout: string; stderr: string };
    return { status: failure.status, output: failure.stdout + failure.stderr };
  }
}

describe('the bundle budget (GR-13)', () => {
  it('passes a build within every budget and says how big each part is', () => {
    const result = run(
      dist(
        {
          'index-a.js': 100_000,
          'vendor-b.js': 20_000,
          'Page-c.js': 60_000,
          'index-d.css': 2_000,
          'bug.png': 500_000,
        },
        'index-a.js',
        ['vendor-b.js'],
      ),
    );

    expect(result.status).toBe(0);
    expect(result.output).toMatch(/OK {3}first load: 12\d\.\d kB gzipped in 2 file\(s\), budget 130 kB/);
    expect(result.output).toMatch(/OK {3}all scripts: 18\d\.\d kB gzipped in 3 file\(s\), budget 250 kB/);
    expect(result.output).toMatch(/OK {3}styles: 2\.\d kB gzipped in 1 file\(s\), budget 5 kB/);
  });

  it('fails when what the first page loads is over, preloads included', () => {
    const result = run(dist({ 'index-a.js': 80_000, 'vendor-b.js': 60_000 }, 'index-a.js', ['vendor-b.js']));

    expect(result.status).toBe(1);
    expect(result.output).toMatch(/OVER first load: 14\d\.\d kB/);
    expect(result.output).toContain('Bundle budget exceeded (GR-13)');
  });

  it('fails when all the scripts together are over, though the first load is within', () => {
    const result = run(dist({ 'index-a.js': 100_000, 'Page-b.js': 100_000, 'Page-c.js': 100_000 }));

    expect(result.status).toBe(1);
    expect(result.output).toMatch(/OK {3}first load/);
    expect(result.output).toMatch(/OVER all scripts: 30\d\.\d kB/);
  });

  it('fails when the styles are over', () => {
    expect(run(dist({ 'index-a.js': 1_000, 'c.css': 6_000 })).status).toBe(1);
  });

  it("fails when index.html loads no script, so the first load can't be measured", () => {
    const result = run(dist({ 'index-a.js': 1_000 }, 'elsewhere.mjs'));

    expect(result.status).toBe(1);
    expect(result.output).toContain('index.html loads no script');
  });

  it('fails when there is no build', () => {
    const result = run(join(tmpdir(), 'no-such-dist-folder'));

    expect(result.status).toBe(1);
    expect(result.output).toContain('run npm run build first');
  });
});
