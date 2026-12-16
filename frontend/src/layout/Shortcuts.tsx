import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router';

/** The shortcuts, as `?` lists them (W18.S5, DEV-047). */
const SHORTCUTS = [
  ['?', 'Show these shortcuts'],
  ['/', 'Search the bugs'],
  ['n', 'New bug'],
  ['l', 'Show the bugs as a list'],
  ['b', 'Show the bugs as a board'],
  ['j', 'Next bug'],
  ['k', 'Previous bug'],
  ['Esc', 'Close this'],
] as const;

/** Whether a key press belongs to something being typed or to a shortcut of the browser's or the system's. */
function notOurs(event: KeyboardEvent): boolean {
  if (event.defaultPrevented || event.ctrlKey || event.metaKey || event.altKey) return true;
  const target = event.target;
  return (
    target instanceof HTMLElement &&
    (target.isContentEditable || ['INPUT', 'TEXTAREA', 'SELECT'].includes(target.tagName))
  );
}

/** The bugs' links on the screen: the list's rows, or the board's cards. */
function bugLinks(): HTMLAnchorElement[] {
  return [
    ...document.querySelectorAll<HTMLAnchorElement>(
      'table[aria-label="Bugs"] tbody a, section[aria-label="Bugs by status"] .board-card a',
    ),
  ];
}

/** Presses the List / Board switch's button, where there is one. */
function pressView(name: string) {
  const group = document.querySelector('[role="group"][aria-label="View"]');
  const button = [...(group?.querySelectorAll('button') ?? [])].find((each) => each.textContent === name);
  button?.click();
}

/**
 * Keyboard shortcuts for someone signed in (W18.S5): `?` lists them, `/` searches, `n` starts a new bug, `l`
 * and `b` switch the list's view, and `j` and `k` move through the bugs. None acts while something is being
 * typed, or with Ctrl, Alt or the command key held.
 */
export function Shortcuts() {
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const before = useRef<HTMLElement | null>(null);
  const close = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if (notOurs(event)) return;
      if (open) {
        if (event.key === 'Escape') {
          event.preventDefault();
          setOpen(false);
          before.current?.focus();
        }
        return;
      }
      const act: Record<string, () => void> = {
        '?': () => {
          before.current = document.activeElement instanceof HTMLElement ? document.activeElement : null;
          setOpen(true);
        },
        '/': () => {
          document.querySelector<HTMLInputElement>('input[aria-label="Search bugs"]')?.focus();
        },
        n: () => {
          void navigate('/bugs/new');
        },
        l: () => {
          pressView('List');
        },
        b: () => {
          pressView('Board');
        },
        j: () => {
          const links = bugLinks();
          const at = links.indexOf(document.activeElement as HTMLAnchorElement);
          links[Math.min(at + 1, links.length - 1)]?.focus();
        },
        k: () => {
          const links = bugLinks();
          const at = links.indexOf(document.activeElement as HTMLAnchorElement);
          links[Math.max(at - 1, 0)]?.focus();
        },
      };
      const action = act[event.key];
      if (action) {
        event.preventDefault();
        action();
      }
    };
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('keydown', onKey);
    };
  }, [navigate, open]);

  useEffect(() => {
    if (open) close.current?.focus();
  }, [open]);

  if (!open) return null;
  return (
    <div className="shortcuts-backdrop">
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="shortcuts-title"
        className="shortcuts card"
        onKeyDown={(event) => {
          // The dialog's one control keeps the focus while it is open.
          if (event.key === 'Tab') event.preventDefault();
        }}
      >
        <h2 id="shortcuts-title">Keyboard shortcuts</h2>
        <table>
          <tbody>
            {SHORTCUTS.map(([key, what]) => (
              <tr key={key}>
                <th scope="row">
                  <kbd>{key}</kbd>
                </th>
                <td>{what}</td>
              </tr>
            ))}
          </tbody>
        </table>
        <button
          type="button"
          ref={close}
          onClick={() => {
            setOpen(false);
            before.current?.focus();
          }}
        >
          Close
        </button>
      </div>
    </div>
  );
}
