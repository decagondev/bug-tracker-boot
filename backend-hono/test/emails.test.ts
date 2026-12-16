import { describe, expect, it } from 'vitest';
import { readEmail } from '../src/emails.ts';
import table from './legacy-emails.json';

// Every input of the Java back end's LegacyEmailsParityTest, and more, with what Jakarta Mail's strict
// InternetAddress answered for it (W16.S3): the address, or null where the admin page says "is not a valid
// email address".
describe('reading an email address as the Java back end does', () => {
  for (const [input, address] of table as [string, string | null][]) {
    it(`reads ${JSON.stringify(input)} as ${JSON.stringify(address)}`, () => {
      expect(readEmail(input)).toBe(address);
    });
  }
});
