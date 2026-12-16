import * as z from 'zod/mini';
import type { components } from '../api/schema';
import type { Priority, Status } from './listParams.ts';
import { formatPercent, parsePercent } from './percent.ts';

type Bug = components['schemas']['BugDto'];
export type BugInput = components['schemas']['BugInput'];

/** The form's fields in the pages' order (BHV-020), with their labels. */
export const FIELDS = {
  componentId: 'Component',
  ownerId: 'Assigned To',
  priority: 'Priority',
  status: 'Status',
  dueDate: 'Due Date',
  percentComplete: 'Percent Complete',
  shortDescription: 'Short Description',
  longDescription: 'Long Description',
  newAttachment: 'Add a new attachment',
} as const;
export type Field = keyof typeof FIELDS;

/** The upload limit (`spring.servlet.multipart.max-file-size`, DEV-046; Stripes' was 10 MB): 2 MB of 1,048,576 bytes. */
export const MAX_UPLOAD_BYTES = 2 * 1024 * 1024;
/** The pages' words for a form over that limit (BadRequestPage.TOO_LARGE). */
export const TOO_LARGE = 'The form is too large to be sent: with its files it may be at most 2 MB.';

const required = (label: string) =>
  z.string().check(z.refine((value) => value.trim() !== '', `${label} is a required field`));

/** What the form checks before sending (BHV-023, BHV-024), with the pages' messages. */
export const bugFormSchema = z.object({
  componentId: z.string(),
  ownerId: z.string(),
  priority: z.string(),
  status: z.string(),
  dueDate: z.string(),
  percentComplete: z.string().check(
    z.superRefine((value, context) => {
      const parsed = parsePercent(value);
      if ('error' in parsed) context.addIssue({ code: 'custom', message: parsed.error });
    }),
  ),
  shortDescription: required(FIELDS.shortDescription),
  longDescription: required(FIELDS.longDescription),
  newAttachment: z.optional(
    z.custom<FileList>().check(z.refine((files) => (files[0]?.size ?? 0) <= MAX_UPLOAD_BYTES, TOO_LARGE)),
  ),
});
export type BugFormValues = z.infer<typeof bugFormSchema>;

/**
 * The report template for a new bug (W18.S4, DEV-047): what was done, what was expected, what happened. It is
 * the box's placeholder, and "Use the report template" puts it in the box; never the box's starting value,
 * which would count as a description and get past "Long Description is a required field" (BHV-024).
 */
export const REPORT_TEMPLATE = 'Steps to reproduce:\n1. \n\nExpected:\n\nActual:\n';

/** Where the cursor goes when the template is put in: on the first step. */
export const TEMPLATE_START = 'Steps to reproduce:\n1. '.length;

/** A new bug's form: Medium and New (DEV-014); the component and owner become the first offered. */
export const NEW_BUG: BugFormValues = {
  componentId: '',
  ownerId: '',
  priority: 'Medium' satisfies Priority,
  status: 'New' satisfies Status,
  dueDate: '',
  percentComplete: '',
  shortDescription: '',
  longDescription: '',
};

/** A stored bug's form (BHV-021): every field, the percentage as a whole percent. */
export function fromBug(bug: Bug): BugFormValues {
  return {
    componentId: bug.component ? String(bug.component.id) : '',
    ownerId: bug.owner ? String(bug.owner.id) : '',
    priority: bug.priority ?? '',
    status: bug.status ?? '',
    dueDate: bug.dueDate ?? '',
    percentComplete: formatPercent(bug.percentComplete),
    shortDescription: bug.shortDescription ?? '',
    longDescription: bug.longDescription ?? '',
  };
}

/** What the API is sent for the form (`POST /bugs`, or `PUT /bugs/{id}` with the version read). */
export function toInput(values: BugFormValues, version?: number | null): BugInput {
  const parsed = parsePercent(values.percentComplete);
  const percentComplete = 'fraction' in parsed ? parsed.fraction : undefined;
  return {
    shortDescription: values.shortDescription,
    longDescription: values.longDescription,
    ...(values.componentId ? { componentId: Number(values.componentId) } : {}),
    ...(values.ownerId ? { ownerId: Number(values.ownerId) } : {}),
    ...(values.priority ? { priority: values.priority } : {}),
    ...(values.status ? { status: values.status } : {}),
    ...(values.dueDate ? { dueDate: values.dueDate } : {}),
    ...(percentComplete === undefined ? {} : { percentComplete }),
    ...(version === undefined || version === null ? {} : { version }),
  };
}

/** The form field an API error names, if it is one of the form's. */
export function fieldOf(apiField: string): Field | undefined {
  return apiField in FIELDS ? (apiField as Field) : undefined;
}
