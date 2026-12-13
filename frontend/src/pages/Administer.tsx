import { ComponentsForm } from '../admin/ComponentsForm.tsx';

/**
 * The admin page (W8.S5…W8.S6, BHV-037): at both of the pages' addresses, `/admin/components` and
 * `/admin/people`, as on the pages. The components form is here; people join it in W8.S6.
 */
export function Administer() {
  return (
    <>
      <title>Bugzooky - Administer Bugzooky</title>
      <h1 className="section-title">Administer Bugzooky</h1>
      <h2 className="subtitle">Components</h2>
      <ComponentsForm />
    </>
  );
}
