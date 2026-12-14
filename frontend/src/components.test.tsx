import { readFileSync } from 'node:fs';
import { renderToString } from 'react-dom/server';
import { describe, expect, it } from 'vitest';
import { Pill } from './components/Pill.tsx';

const css = readFileSync(new URL('./styles/app.css', import.meta.url), 'utf8');
/** The declarations of the rule whose selector list has this selector. */
function rule(selector: string): string {
  const escaped = selector.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const found = new RegExp(`(?:^|\\n)(?:[^{}\\n]*,\\n)*${escaped}(?:,\\n[^{}]*)? \\{([^}]*)\\}`).exec(css);
  return found?.[1] ?? '';
}

describe('a pill', () => {
  it('shows the word, with the class of its priority or status', () => {
    expect(renderToString(<Pill value="Critical" />)).toBe(
      '<span class="pill pill-critical">Critical</span>',
    );
    expect(renderToString(<Pill value="Resolved" />)).toBe(
      '<span class="pill pill-resolved">Resolved</span>',
    );
  });

  it('draws a word the design has no colour for as the quietest pill, still with its word', () => {
    expect(renderToString(<Pill value="Urgent" />)).toBe('<span class="pill pill-low">Urgent</span>');
  });

  it('is nothing for a bug with no priority or status', () => {
    expect(renderToString(<Pill value={null} />)).toBe('');
  });

  it.each(['blocker', 'critical', 'high', 'medium', 'low', 'new', 'assigned', 'resolved'])(
    'has the tint and ink of the design for %s',
    (name) => {
      expect(rule(`.pill-${name}`)).toContain(`background-color: var(--bz-pill-${name}-bg);`);
      expect(rule(`.pill-${name}`)).toContain(`color: var(--bz-pill-${name}-fg);`);
    },
  );

  it('draws Closed and Trivial as Low: the design gives them no colours of their own', () => {
    expect(rule('.pill-low')).toContain('--bz-pill-low-bg');
    expect(rule('.pill-closed')).toBe(rule('.pill-low'));
    expect(rule('.pill-trivial')).toBe(rule('.pill-low'));
  });
});

describe('the shared pieces (design.md "Components")', () => {
  it('make the button that sends a form the primary one, and the others secondary', () => {
    expect(rule("button[type='submit']")).toContain('background-color: var(--bz-accent);');
    expect(rule("button[type='submit']")).toContain('color: var(--bz-on-accent);');
    expect(rule('.button')).toContain('background-color: var(--bz-surface);');
    expect(rule('.button')).toContain('border: 1px solid var(--bz-border-strong);');
  });

  it('give inputs and buttons the same height, 44 px, big enough for a finger', () => {
    expect(css).toMatch(/--bz-control-height|min-height: var\(--bz-control-height\)/);
    expect(rule('textarea')).toContain('min-height: var(--bz-control-height);');
    expect(rule('.button')).toContain('min-height: var(--bz-control-height);');
  });

  it('draw a card and a table on the surface, with the card radius', () => {
    for (const piece of ['.card', 'table.display']) {
      expect(rule(piece)).toContain('background-color: var(--bz-surface);');
      expect(rule(piece)).toContain('border: 1px solid var(--bz-border);');
      expect(rule(piece)).toContain('border-radius: var(--bz-radius-card);');
    }
  });

  it('mark a field in error with the danger colour on its edge', () => {
    expect(rule("[aria-invalid='true']")).toContain('border-color: var(--bz-danger);');
    expect(rule('.error')).toContain('color: var(--bz-danger);');
  });

  it('show what has the keyboard focus', () => {
    expect(rule(':focus-visible')).toContain('outline: 2px solid var(--bz-accent);');
  });

  it('have no rule left for what the shell no longer has', () => {
    expect(css).not.toMatch(/\.footer|\.login-info|\.panel|\.header-title/);
  });
});
