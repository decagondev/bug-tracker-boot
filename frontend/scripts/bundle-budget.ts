// GR-13 (W7.S7; first load and total from W8.S2): the built app stays within its size budget, gzipped, as the
// browser downloads it. Usage: node scripts/bundle-budget.ts [dist folder]. Exits 1 when a budget is exceeded.
//   first load: the scripts index.html loads and preloads, which every reader waits for;
//   all scripts: every chunk, pages loaded on demand included (splitting can't dodge this one);
//   styles: every stylesheet.
import { readdirSync, readFileSync } from 'node:fs';
import { basename, join } from 'node:path';
import { gzipSync } from 'node:zlib';

/** Kilobytes (1,000 bytes), gzipped. */
// styles raised from 5 to 6 kB in W22.S4: every stylesheet counts, so no splitting helps; Wave 22 added the watch
// toggle, the mention list and the bell.
export const BUDGET_KB = { firstLoad: 130, allScripts: 250, styles: 6 } as const;

const folder = process.argv[2] ?? 'dist';
const assets = join(folder, 'assets');
let names: string[];
let page: string;
try {
  names = readdirSync(assets);
  page = readFileSync(join(folder, 'index.html'), 'utf8');
} catch {
  console.error(`Bundle budget: no ${assets} or index.html in ${folder}; run npm run build first.`);
  process.exit(1);
}

const loaded = new Set(
  [...page.matchAll(/<(?:script[^>]*\bsrc|link[^>]*rel="modulepreload"[^>]*\bhref)="([^"]+\.js)"/g)].map(
    (m) => basename(m[1]),
  ),
);
const gzipped = (files: string[]) =>
  files.reduce((sum, name) => sum + gzipSync(readFileSync(join(assets, name))).length, 0) / 1000;
const scripts = names.filter((name) => name.endsWith('.js'));
const checks: [string, string[], number][] = [
  ['first load', scripts.filter((name) => loaded.has(name)), BUDGET_KB.firstLoad],
  ['all scripts', scripts, BUDGET_KB.allScripts],
  ['styles', names.filter((name) => name.endsWith('.css')), BUDGET_KB.styles],
];

let failed = false;
for (const [label, files, budget] of checks) {
  const kb = gzipped(files);
  const within = kb <= budget;
  failed ||= !within;
  console.log(
    `${within ? 'OK  ' : 'OVER'} ${label}: ${kb.toFixed(1)} kB gzipped in ${String(files.length)} file(s), budget ${String(budget)} kB`,
  );
}
if (loaded.size === 0) {
  console.error('Bundle budget: index.html loads no script from assets/.');
  failed = true;
}
if (failed) {
  console.error(
    'Bundle budget exceeded (GR-13): make the app smaller, or raise the budget in a reviewed commit.',
  );
  process.exit(1);
}
