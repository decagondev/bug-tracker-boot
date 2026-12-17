const two = (n: number) => String(n).padStart(2, '0');

/**
 * A pasted file's name (W20.S5): a browser names a screenshot "image.png" whatever it is, so that one is named
 * for when it was pasted, `screenshot-2026-12-17-090507.png`; a file with a name of its own keeps it.
 */
export function pastedName(file: File, at: Date): File {
  const generic = /^image\.(\w+)$/.exec(file.name);
  if (!generic && file.name !== '') return file;
  const kind = generic?.[1] ?? (file.type.startsWith('image/') ? file.type.slice('image/'.length) : 'bin');
  const stamp = `${String(at.getFullYear())}-${two(at.getMonth() + 1)}-${two(at.getDate())}-${two(at.getHours())}${two(at.getMinutes())}${two(at.getSeconds())}`;
  return new File([file], `screenshot-${stamp}.${kind}`, {
    type: file.type,
    lastModified: file.lastModified,
  });
}
