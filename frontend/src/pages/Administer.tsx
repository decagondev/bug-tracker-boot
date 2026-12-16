import { ComponentsForm } from '../admin/ComponentsForm.tsx';
import { pageTitle } from '../brand/name.ts';
import { PeopleForm } from '../admin/PeopleForm.tsx';

/**
 * The admin page (W8.S5…W8.S6, BHV-037): at both of the pages' addresses, `/admin/components` and
 * `/admin/people`, as on the pages: the people form, then the components form.
 */
export function Administer() {
  return (
    <>
      <title>{pageTitle('Administer')}</title>
      <h1 className="section-title">Administer</h1>
      <p className="lead">The people who can be assigned bugs, and the components bugs belong to.</p>
      <div className="admin-columns">
        <section className="admin-people">
          <h2 className="subtitle">People</h2>
          <PeopleForm />
        </section>
        <section className="admin-components">
          <h2 className="subtitle">Components</h2>
          <ComponentsForm />
        </section>
      </div>
    </>
  );
}
