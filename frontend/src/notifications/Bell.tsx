import { useQuery } from '@tanstack/react-query';
import { lazy, Suspense, useEffect, useRef, useState } from 'react';
import { useApi } from '../api/apiContext.ts';
import { notificationsQuery } from './queries.ts';

// The list is loaded when the bell first opens, keeping the first page's scripts within GR-13's budget.
const BellPanel = lazy(() => import('./BellPanel.tsx'));

/**
 * The bell in the header (W22.S4, ADR-024): how many notifications are unread, asked again every minute and
 * when the window comes back, and on a press the list of the newest. Escape or a click outside closes it.
 */
export function Bell() {
  const client = useApi();
  const [open, setOpen] = useState(false);
  const button = useRef<HTMLButtonElement>(null);
  const wrapper = useRef<HTMLDivElement>(null);
  const unread = useQuery(notificationsQuery(client)).data?.unread ?? 0;

  useEffect(() => {
    if (!open) return;
    const outside = (event: MouseEvent) => {
      if (!wrapper.current?.contains(event.target as Node)) setOpen(false);
    };
    document.addEventListener('mousedown', outside);
    return () => {
      document.removeEventListener('mousedown', outside);
    };
  }, [open]);

  return (
    <div
      className="bell"
      ref={wrapper}
      onKeyDown={(event) => {
        if (event.key === 'Escape' && open) {
          event.preventDefault();
          setOpen(false);
          button.current?.focus();
        }
      }}
    >
      <button
        ref={button}
        type="button"
        className="bell-button"
        aria-expanded={open}
        aria-controls="notifications"
        title="Notifications"
        onClick={() => {
          setOpen(!open);
        }}
      >
        <svg
          aria-hidden="true"
          width="18"
          height="18"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
        >
          <path d="M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9" />
          <path d="M13.7 21a2 2 0 0 1-3.4 0" />
        </svg>
        <span className="visually-hidden">Notifications</span>
        {unread > 0 ? (
          <span className="bell-count">
            {unread > 99 ? '99+' : unread}
            <span className="visually-hidden"> unread</span>
          </span>
        ) : null}
      </button>
      {open ? (
        <Suspense fallback={null}>
          <BellPanel
            onOpen={() => {
              setOpen(false);
            }}
          />
        </Suspense>
      ) : null}
    </div>
  );
}
