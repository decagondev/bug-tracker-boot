// GR-13 (W7.S7): the built app stays within its size budget, gzipped, as the browser downloads it.
// Usage: node scripts/bundle-budget.ts [dist folder]. Exits 1 when a budget is exceeded.
import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { gzipSync } from 'node:zlib';

/** Kilobytes (1,000 bytes), gzipped, for all the files of each kind together. */
export const BUDGET_KB = { js: 130, css: 5 } as const;

const folder = process.argv[2] ?? 'dist';
const assets = join(folder, 'assets');
let names: string[];
try {
  names = readdirSync(assets);
} catch {
  console.error(`Bundle budget: no ${assets}; run npm run build first.`);
  process.exit(1);
}

let failed = false;
for (const kind of ['js', 'css'] as const) {
  const files = names.filter((name) => name.endsWith(`.${kind}`));
  const bytes = files.reduce((sum, name) => sum + gzipSync(readFileSync(join(assets, name))).length, 0);
  const kb = bytes / 1000;
  const within = kb <= BUDGET_KB[kind];
  failed ||= !within;
  console.log(
    `${within ? 'OK  ' : 'OVER'} ${kind}: ${kb.toFixed(1)} kB gzipped in ${String(files.length)} file(s), budget ${String(BUDGET_KB[kind])} kB`,
  );
}
if (failed) {
  console.error(
    'Bundle budget exceeded (GR-13): make the app smaller, or raise the budget in a reviewed commit.',
  );
  process.exit(1);
}
