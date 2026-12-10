# Screenshot gallery

What the app looks like, slice by slice. The legacy screens below are the "before" picture; later
shots of the Thymeleaf pages (Wave 3) and the React app (Wave 8) can be compared against them. The
docs site shows these on its **Gallery** page and as thumbnails on the matching devlog entry.

## How to add a shot

Add a shot whenever a slice changes something you can see (Definition of Done). Save the image in
`docs/gallery/` as `w<wave>-<short-name>.jpg` or `.png`, at most about 300 KB, then add an entry
under **Shots**, newest first:

```markdown
### <What the screen is>

- **Slice:** W<n>.S<n> (the slice that took it; its devlog entry shows the thumbnail)
- **Date:** YYYY-MM-DD
- **Image:** gallery/<file>
- **App version:** `baseline/wave-0`, a commit, or "HEAD"
- **Shows:** One or two sentences: what to notice.
```

Use seed data (restart the app, or `POST /__test/reset` in the `test` profile) so shots compare
like for like. Never include real personal data. Until Playwright exists (W7.S6), shots are taken by
hand in a browser at about 1280×800.

## Shots

### Login error shown (DEV-001)

- **Slice:** W1.S14
- **Date:** 2026-12-10
- **Image:** gallery/w1-login-error.jpg
- **App version:** HEAD (W1.S14)
- **Shows:** A wrong password now says why: "The Password entered does not match the Password on
  file." Compare with the legacy login page below, which showed nothing (BUG-008).

### Legacy admin: people and components

- **Slice:** W0.S12
- **Date:** 2026-12-10
- **Image:** gallery/w0-legacy-admin.jpg
- **App version:** `baseline/wave-0` behaviour (HEAD at W1.S3)
- **Shows:** Inline-editable tables with a blank row for adding and a delete checkbox per row. Note
  the passwords aren't shown here, but they are stored in plain text (RISK-001).

### Legacy edit bug form

- **Slice:** W0.S12
- **Date:** 2026-12-10
- **Image:** gallery/w0-legacy-edit-bug.jpg
- **App version:** `baseline/wave-0` behaviour (HEAD at W1.S3)
- **Shows:** Bug 1 in the seed data. Status is a radio group, percent complete is free text (BHV-024),
  and attachments are uploaded in the same form (multipart).

### Legacy bug list

- **Slice:** W0.S12
- **Date:** 2026-12-10
- **Image:** gallery/w0-legacy-bug-list.jpg
- **App version:** `baseline/wave-0` behaviour (HEAD at W1.S3)
- **Shows:** The five seed bugs logged in as Scooby Doo, with a checkbox per row for Bulk Edit and the
  source-viewer footer every legacy page has (BUG-002, BUG-015).

### Legacy login page

- **Slice:** W0.S12
- **Date:** 2026-12-10
- **Image:** gallery/w0-legacy-login.jpg
- **App version:** `baseline/wave-0` behaviour (HEAD at W1.S3)
- **Shows:** The original Stripes demo layout. A wrong password showed no error here (BUG-008, fixed
  in W1.S14).
