import { useParams } from 'react-router';
import { Placeholder } from './Placeholder.tsx';

/** A bug's edit page, until W8.S2 builds it: a link to the page that edits it. */
export function EditBugPlaceholder() {
  const { id = '' } = useParams();
  return <Placeholder title="Edit Bug" page={`/examples/bugs/${encodeURIComponent(id)}`} />;
}
