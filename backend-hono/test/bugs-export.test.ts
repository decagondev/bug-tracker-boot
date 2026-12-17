import { env } from 'cloudflare:workers';
import { beforeEach, describe, expect, it } from 'vitest';
import { HEADER, bugsCsv, text } from '../src/csv.ts';
import { reseed } from '../src/seed.ts';
import { Client } from './client.ts';

// BugsExportApiTest and BugsCsvTest (W20.S4, US-40): every bug the list's filters and sort match, not a page,
// as a CSV file: a byte-order mark, a header row, CRLF line ends, fields quoted as needed, formulas disarmed.
const EXPORT = '/api/v1/bugs/export';

let web: Client;
beforeEach(async () => {
  await reseed(env.DB, new Date('2026-12-16T09:00:00Z'));
  web = new Client();
  await web.login('scooby', 'scooby');
});

async function lines(query = ''): Promise<string[]> {
  const res = await web.get(`${EXPORT}${query}`);
  expect(res.status).toBe(200);
  expect(res.headers.get('Content-Type')).toMatch(/^text\/csv/);
  expect(res.headers.get('Content-Disposition')).toBe('attachment; filename="bugs.csv"');
  const body = await res.text();
  // Response.text() drops a leading byte-order mark; the bytes keep it.
  expect(body.endsWith('\r\n')).toBe(true);
  return body
    .replace(/^\uFEFF/, '')
    .split('\r\n')
    .slice(0, -1);
}

const ids = (all: string[]) => all.slice(1).map((l) => l.slice(0, l.indexOf(',')));

describe('the list as CSV', () => {
  it('gives every matching bug with the list’s filters and sort, and a header', async () => {
    const all = await lines();
    expect(all[0]).toBe(HEADER);
    expect(ids(all)).toEqual(['0', '1', '2', '3', '4']);
    expect(all[4]).toMatch(/^3,Oh good lord - I found a fourth bug\.,New,Critical,Component 3,scooby,/);

    expect(ids(await lines('?status=New&sort=id,desc'))).toEqual(['4', '3', '2']);
    expect(ids(await lines('?q=fourth'))).toEqual(['3']);
    expect(ids(await lines('?ownerId=999'))).toEqual([]);
  });

  it('starts with a byte-order mark', async () => {
    const bytes = new Uint8Array(await (await web.get(EXPORT)).arrayBuffer());
    expect([...bytes.slice(0, 3)]).toEqual([0xef, 0xbb, 0xbf]);
  });

  it('is not paged, even past a page’s worth', async () => {
    for (let i = 0; i < 101; i++) {
      const res = await web.json('POST', '/api/v1/bugs', {
        shortDescription: `Filed ${String(i)}`,
        longDescription: 'Filed to fill more than a page of the export',
        priority: 'Low',
        status: 'New',
      });
      expect(res.status).toBe(201);
    }

    expect(ids(await lines())).toHaveLength(106);
  });

  it('quotes what needs it and disarms formulas', async () => {
    await web.json('POST', '/api/v1/bugs', {
      shortDescription: 'Crash, then "hang"',
      longDescription: 'Commas and quotes in the title',
      priority: 'Low',
      status: 'New',
    });
    await web.json('POST', '/api/v1/bugs', {
      shortDescription: '=HYPERLINK("x")',
      longDescription: 'A title that looks like a formula',
      priority: 'Low',
      status: 'New',
    });

    const listed = await lines('?priority=Low');

    expect(listed[1]).toMatch(/^5,"Crash, then ""hang""",New,Low,,,/);
    expect(listed[2]).toMatch(/^6,"'=HYPERLINK\(""x""\)",New,Low,,,/);
  });

  it('refuses what the list refuses, and ignores a page it has none of', async () => {
    const refused = await web.get(`${EXPORT}?sort=nonsense`);
    expect(refused.status).toBe(400);
    expect(refused.headers.get('Content-Type')).toMatch(/^application\/problem\+json/);
    expect((await web.get(`${EXPORT}?page=abc`)).status).toBe(200);
  });
});

describe('the CSV itself', () => {
  it('writes a row per bug, with CRLF, empty fields for what is missing, and whole numbers bare', () => {
    expect(
      bugsCsv([
        {
          id: 7,
          shortDescription: 'Crash',
          status: 'New',
          priority: 'Low',
          component: { name: 'Parser' },
          owner: { username: 'scooby' },
          openDate: '2026-11-10T09:00:00Z',
          updatedDate: '2026-12-16T09:00:00.120Z',
          dueDate: '2026-12-31',
          percentComplete: 25,
        },
        {
          id: 8,
          shortDescription: 'Bare',
          status: 'Closed',
          priority: 'High',
          component: null,
          owner: null,
          openDate: null,
          updatedDate: null,
          dueDate: null,
          percentComplete: null,
        },
      ]),
    ).toBe(
      `\uFEFF${HEADER}\r\n7,Crash,New,Low,Parser,scooby,2026-11-10T09:00:00Z,2026-12-16T09:00:00.120Z,2026-12-31,25\r\n8,Bare,Closed,High,,,,,,\r\n`,
    );
  });

  it('quotes a comma, a quote, a line break or an edge space, and disarms formulas', () => {
    expect(text('plain words')).toBe('plain words');
    expect(text('a,b')).toBe('"a,b"');
    expect(text('say "hi"')).toBe('"say ""hi"""');
    expect(text('one\ntwo')).toBe('"one\ntwo"');
    expect(text(' lead')).toBe('" lead"');
    expect(text('trail ')).toBe('"trail "');
    expect(text(null)).toBe('');
    for (const start of ['=', '+', '-', '@']) expect(text(`${start}1`)).toBe(`'${start}1`);
    expect(text('\t1')).toBe("'\t1");
    expect(text('\rx')).toBe('"\'\rx"');
    expect(text('a=b')).toBe('a=b');
  });
});
