/**
 * A form's refusals, listed as the pages' `<stripes:errors/>` listed them (W8.S8). The alert role is on a
 * wrapper, not the list: a role on the `<ul>` would take its list semantics away, and screen readers would
 * no longer say how many messages there are. Nothing shows when there are none.
 */
export function ErrorList({ messages }: { messages: readonly string[] }) {
  if (messages.length === 0) return null;
  return (
    <div role="alert">
      <ul className="error errors">
        {messages.map((message, index) => (
          <li key={`${String(index)}-${message}`}>{message}</li>
        ))}
      </ul>
    </div>
  );
}
