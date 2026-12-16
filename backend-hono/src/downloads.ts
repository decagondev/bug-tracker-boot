/** Sent as it is inside quotes, and not percent-decoded by browsers. */
const plain = (c: number) => c >= 0x20 && c < 0x7f && c !== 0x22 && c !== 0x5c && c !== 0x25;
/** RFC 8187 attr-char: sent unencoded in `filename*`. */
const attrChar = (c: number) =>
  (c >= 0x61 && c <= 0x7a) ||
  (c >= 0x41 && c <= 0x5a) ||
  (c >= 0x30 && c <= 0x39) ||
  '!#$&+-.^_`|~'.includes(String.fromCharCode(c));

/**
 * A download's Content-Disposition, as the Java back end's `DownloadNames` writes it (DEV-012): a plain
 * name as it is; any other twice, `filename` with each other character as `_` and `filename*` exactly in
 * UTF-8; no name, just "attachment".
 */
export function contentDisposition(name: string | null): string {
  if (name === null) return 'attachment';
  const codePoints = Array.from(name, (ch) => ch.codePointAt(0) ?? 0);
  if (codePoints.every(plain)) return `attachment;filename="${name}"`;
  const fallback = Array.from(name, (ch) => (plain(ch.codePointAt(0) ?? 0) ? ch : '_')).join('');
  const encoded = [...new TextEncoder().encode(name)]
    .map((b) => (attrChar(b) ? String.fromCharCode(b) : `%${b.toString(16).toUpperCase().padStart(2, '0')}`))
    .join('');
  return `attachment;filename="${fallback}";filename*=UTF-8''${encoded}`;
}

const TOKEN = "[!#$%&'*+\\-.^_`|~0-9A-Za-z]+";
const MEDIA_TYPE = new RegExp(`^${TOKEN}/${TOKEN}(\\s*;\\s*${TOKEN}=(${TOKEN}|"[^"]*"))*$`);

/** The stored type if it is one (Spring's `MediaType.parseMediaType`), else application/octet-stream. */
export function mediaType(stored: string): string {
  const trimmed = stored.trim();
  return MEDIA_TYPE.test(trimmed) ? trimmed : 'application/octet-stream';
}
