/** A page the app doesn't have yet (W7.S4): its title, and a link to the working page it will replace in Wave 8. */
export function Placeholder({ title, page }: { title: string; page: string }) {
  return (
    <>
      <title>{`Bugzooky - ${title}`}</title>
      <h1 className="section-title">{title}</h1>
      <p>
        This page comes to the React app in Wave 8. Until then, use <a href={page}>the {title} page</a>.
      </p>
    </>
  );
}
