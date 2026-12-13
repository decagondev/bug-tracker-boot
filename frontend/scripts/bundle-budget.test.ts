import { execFileSync } from 'node:child_process';
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { randomBytes } from 'node:crypto';
import { afterEach, describe, expect, it } from 'vitest';

const folders: string[] = [];
afterEach(() => {
  for (const folder of folders.splice(0)) rmSync(folder, { recursive: true, force: true });
});

/** A dist folder holding the given files in assets/. Random bytes don't compress: their size is what counts. */
function dist(files: Record<string, number>): string {
  const folder = mkdtempSync(join(tmpdir(), 'budget-'));
  folders.push(folder);
  mkdirSync(join(folder, 'assets'));
  for (const [name, size] of Object.entries(files))
    writeFileSync(join(folder, 'assets', name), randomBytes(size));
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
  it('passes a build within the budget and says how big it is', () => {
    const result = run(
      dist({ 'index-a.js': 60_000, 'vendor-b.js': 60_000, 'index-c.css': 2_000, 'bug.png': 500_000 }),
    );

    expect(result.status).toBe(0);
    expect(result.output).toMatch(/OK {3}js: 12\d\.\d kB gzipped in 2 file\(s\), budget 130 kB/);
    expect(result.output).toMatch(/OK {3}css: 2\.\d kB gzipped in 1 file\(s\), budget 5 kB/);
  });

  it('fails when all the scripts together are over, though each is under', () => {
    const result = run(dist({ 'a.js': 70_000, 'b.js': 70_000, 'c.css': 1_000 }));

    expect(result.status).toBe(1);
    expect(result.output).toMatch(/OVER js: 14\d\.\d kB/);
    expect(result.output).toContain('Bundle budget exceeded (GR-13)');
  });

  it('fails when the styles are over', () => {
    expect(run(dist({ 'a.js': 1_000, 'c.css': 6_000 })).status).toBe(1);
  });

  it('fails when there is no build', () => {
    const result = run(join(tmpdir(), 'no-such-dist-folder'));

    expect(result.status).toBe(1);
    expect(result.output).toContain('run npm run build first');
  });
});
