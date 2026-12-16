// W17.S4: deploys the app to Cloudflare: `npm run deploy` here. It builds the React app into the Worker's assets
// (LANES_BACKEND=hono, W17.S1), applies the database's new migrations to the live D1 database `lanes`, and
// deploys the Worker `lanes`, which serves the app and the API together. Check the live app afterwards with the
// read-only smoke checks (docs/README.md, "Hosting on Cloudflare").
import { execFileSync } from 'node:child_process';
import { resolve } from 'node:path';

const here = import.meta.dirname;
const env = { ...process.env, WRANGLER_SEND_METRICS: 'false' };

function run(command, args, cwd, extra = {}) {
  console.log(`> ${command} ${args.join(' ')}`);
  // npm and npx are .cmd files on Windows, which only a shell runs.
  execFileSync(command, args, {
    cwd,
    stdio: 'inherit',
    shell: process.platform === 'win32',
    env: { ...env, ...extra },
  });
}

run('npm', ['run', 'build'], resolve(here, '../frontend'), { LANES_BACKEND: 'hono' });
run('npx', ['wrangler', 'd1', 'migrations', 'apply', 'lanes', '--remote', '--config', 'wrangler.toml'], here);
run('npx', ['wrangler', 'deploy', '--config', 'wrangler.toml'], here);
