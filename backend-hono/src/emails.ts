/**
 * An email address read as the Java back end reads one (LegacyEmails, BHV-039): Jakarta Mail's strict
 * `new InternetAddress(text.trim(), true).getAddress()`, which must contain "@". Ported from Jakarta Mail's
 * `InternetAddress.parse` and `checkAddress`, quirks included: a comment ends the address (`a@b(c).tv` is
 * `a@b`), a group is kept whole (`g: a@b.tv;`), and a phrase before `<…>` is dropped. `test/legacy-emails.json`
 * is the table Jakarta Mail itself answered.
 */
export function readEmail(text: string): string | null {
  try {
    const addresses = parse(javaTrim(text));
    if (addresses.length !== 1) return null;
    const [address = ''] = addresses;
    if (isGroup(address)) group(address);
    else checkAddress(address, true, true);
    return address.includes('@') ? address : null;
  } catch (e) {
    if (e instanceof AddressError) return null;
    throw e;
  }
}

/** Java's `String.trim`: every character up to a space, at either end. */
export function javaTrim(text: string): string {
  let start = 0;
  let end = text.length;
  while (start < end && text.charCodeAt(start) <= 32) start++;
  while (end > start && text.charCodeAt(end - 1) <= 32) end--;
  return text.slice(start, end);
}

class AddressError extends Error {}

const fail = (reason: string): never => {
  throw new AddressError(reason);
};

const SPECIALS_NO_DOT = '()<>,;:\\"[]@';
const isGroup = (address: string) => address.endsWith(';') && address.indexOf(':') > 0;
const letterOrDigit = (c: string) => /^[\p{L}\p{Nd}]$/u.test(c);

/** A group's members, read strictly: only to refuse a group whose members aren't addresses. */
function group(address: string) {
  const members = address.slice(address.indexOf(':') + 1, -1);
  parse(members);
}

/** Jakarta Mail's strict `parse`: the addresses in the text, or an `AddressError`. */
function parse(s: string): string[] {
  const found: string[] = [];
  let start = -1;
  let end = -1;
  let inGroup = false;
  let routeAddr = false;
  const add = (addr: string) => {
    checkAddress(addr, routeAddr, false);
    found.push(addr);
    routeAddr = false;
    start = end = -1;
  };
  for (let i = 0; i < s.length; i++) {
    const c = s.charAt(i);
    switch (c) {
      case '(': {
        if (start >= 0 && end === -1) end = i;
        let nesting = 1;
        for (i++; i < s.length && nesting > 0; i++) {
          const d = s.charAt(i);
          if (d === '\\') i++;
          else if (d === '(') nesting++;
          else if (d === ')') nesting--;
        }
        if (nesting > 0) fail("Missing ')'");
        i--;
        break;
      }
      case ')':
        fail("Missing '('");
        break;
      case '<': {
        if (routeAddr) fail('Extra route-addr');
        const opening = i;
        let quoted = false;
        for (i++; i < s.length; i++) {
          const d = s.charAt(i);
          if (d === '\\') i++;
          else if (d === '"') quoted = !quoted;
          else if (d === '>' && !quoted) break;
        }
        if (quoted) fail("Missing '\"'");
        if (i >= s.length) fail("Missing '>'");
        if (!inGroup) start = opening + 1;
        routeAddr = true;
        end = i;
        break;
      }
      case '>':
        fail("Missing '<'");
        break;
      case '"':
        if (start === -1) start = i;
        for (i++; i < s.length; i++) {
          const d = s.charAt(i);
          if (d === '\\') i++;
          else if (d === '"') break;
        }
        if (i >= s.length) fail("Missing '\"'");
        break;
      case '[':
        if (start === -1) start = i;
        for (i++; i < s.length; i++) {
          const d = s.charAt(i);
          if (d === '\\') i++;
          else if (d === ']') break;
        }
        if (i >= s.length) fail("Missing ']'");
        break;
      case ';':
        if (start === -1) {
          routeAddr = false;
          start = end = -1;
          break;
        }
        if (inGroup) {
          inGroup = false;
          found.push(javaTrim(s.slice(start, i + 1)));
          routeAddr = false;
          start = end = -1;
          break;
        }
        fail('Illegal semicolon, not in group');
        break;
      case ',':
        if (start === -1) {
          routeAddr = false;
          start = end = -1;
          break;
        }
        if (inGroup) {
          routeAddr = false;
          break;
        }
        add(javaTrim(s.slice(start, end === -1 ? i : end)));
        break;
      case ':':
        if (inGroup) fail('Nested group');
        if (start === -1) start = i;
        inGroup = true;
        break;
      case ' ':
      case '\t':
      case '\r':
      case '\n':
        break;
      default:
        if (start === -1) start = i;
    }
  }
  if (start >= 0) add(javaTrim(s.slice(start, end === -1 ? s.length : end)));
  return found;
}

/** Jakarta Mail's `checkAddress`: RFC 822's local part, RFC 1034's domain; `validate` needs "@domain". */
function checkAddress(addr: string, routeAddr: boolean, validate: boolean) {
  if (addr.length === 0) fail('Empty address');
  let start = 0;
  if (routeAddr && addr.startsWith('@')) {
    for (let i = indexOfAny(addr, ',:', start); i >= 0; i = indexOfAny(addr, ',:', start)) {
      if (addr.charAt(start) !== '@') fail('Illegal route-addr');
      if (addr.charAt(i) === ':') {
        start = i + 1;
        break;
      }
      start = i + 1;
    }
  }
  let c = '';
  let last = '';
  let quoted = false;
  let i = start;
  for (; i < addr.length; i++) {
    last = c;
    c = addr.charAt(i);
    if (c === '\\' || last === '\\') continue;
    if (c === '"') {
      if (quoted) {
        if (validate && i + 1 < addr.length && addr.charAt(i + 1) !== '@') fail('Quote not at end');
        quoted = false;
      } else {
        if (validate && i !== 0) fail('Quote not at start');
        quoted = true;
      }
      continue;
    }
    if (quoted) continue;
    if (c === '.') {
      if (i === start) fail('Local address starts with dot');
      if (last === '.') fail('Local address contains dot-dot');
    }
    if (c === '@') {
      if (i === 0) fail('Missing local name');
      if (last === '.') fail('Local address ends with dot');
      break;
    }
    const code = c.charCodeAt(0);
    if (code <= 32 || code === 127) fail('Local address contains control or whitespace');
    if (SPECIALS_NO_DOT.includes(c)) fail('Local address contains illegal character');
  }
  if (quoted) fail('Unterminated quote');
  if (c !== '@') {
    if (validate) fail("Missing final '@domain'");
    return;
  }
  start = i + 1;
  if (start >= addr.length) fail('Missing domain');
  if (addr.charAt(start) === '.') fail('Domain starts with dot');
  let literal = false;
  for (i = start; i < addr.length; i++) {
    c = addr.charAt(i);
    const code = c.charCodeAt(0);
    if (c === '[') {
      if (i !== start) fail('Domain literal not at start of domain');
      literal = true;
    } else if (c === ']') {
      if (i !== addr.length - 1) fail('Domain literal end not at end of domain');
      literal = false;
    } else if (code <= 32 || code === 127) {
      fail('Domain contains control or whitespace');
    } else if (!literal) {
      if (!(letterOrDigit(c) || c === '-' || c === '.')) fail('Domain contains illegal character');
      if (c === '.' && last === '.') fail('Domain contains dot-dot');
    }
    last = c;
  }
  if (last === '.') fail('Domain ends with dot');
}

function indexOfAny(s: string, any: string, from: number): number {
  for (let i = from; i < s.length; i++) if (any.includes(s.charAt(i))) return i;
  return -1;
}
