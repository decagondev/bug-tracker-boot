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
hand in a browser at about 1280×800, or, for screens that need steps first (W6.S3 on),
`scripts/GalleryShot.java`: headless Edge or Chrome in a throwaway profile, with steps such as
`login=…`, `go=…`, `js=…` and `until=…` (see the script's comment).

## Shots

### The bell, opened

- **Slice:** W22.S5
- **Date:** 2026-12-17
- **Image:** gallery/w22-bell.png
- **App version:** HEAD (seed data on the Java back end; shaggy has just mentioned scooby on bug 3)
- **Shows:** The bell in the header with one unread (W22.S4), and its list: who did what to which bug, how long
  ago, unread ones bold with a dot, and Mark all read.

### Mentioning someone in a comment

- **Slice:** W22.S5
- **Date:** 2026-12-17
- **Image:** gallery/w22-mention.png
- **App version:** HEAD (seed data on the Java back end)
- **Shows:** Typing an @ in the comment box offers the people to mention, everyone but the writer (W22.S3); the
  arrows move through them and Enter, Tab or a click writes the username in.

### Tidying labels on the Administer page

- **Slice:** W21.S6
- **Date:** 2026-12-17
- **Image:** gallery/w21-admin-labels.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers and clock)
- **Shows:** The Labels section (W21.S3): each label's name in a box with how many bugs have it, Rename and
  Delete; renaming one to another's name merges the two.

### A bug's labels and links on its form

- **Slice:** W21.S6
- **Date:** 2026-12-17
- **Image:** gallery/w21-form-links.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers and clock)
- **Shows:** The Labels field with its tags (W21.S2), and the Links panel (W21.S5): a closed bug that
  duplicates this one and a related bug, each opening that bug, then a kind and a bug number to add one.

### The list: labels, a label filter, a blocked bug

- **Slice:** W21.S6
- **Date:** 2026-12-17
- **Image:** gallery/w21-list.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers and clock)
- **Shows:** Labels under the descriptions and the Label filter (W21.S2), and bug 2 marked "Blocked by #1",
  an open bug that blocks it (W21.S5).

### Your own comment, edited; pasting a screenshot

- **Slice:** W20.S6
- **Date:** 2026-12-17
- **Image:** gallery/w20-comment-edit.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers and clock)
- **Shows:** Under the signed-in person's own comment, Edit and Delete (W20.S3), and "edited" beside its time;
  Shaggy's comment offers neither. Above, the attachments panel says a screenshot can be pasted (W20.S5).

### The list: "Reported by me", search in comments, Export CSV

- **Slice:** W20.S6
- **Date:** 2026-12-17
- **Image:** gallery/w20-list.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers and clock)
- **Shows:** "Reported by me" beside "Assigned to me" (W20.S1), the search box that now reads descriptions
  and comments (W20.S2), and "Export CSV" beside Bulk edit, downloading what the filters show (W20.S4).

### A bug's activity: its changes and comments, one timeline

- **Slice:** W19.S5
- **Date:** 2026-12-16
- **Image:** gallery/w19-activity.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers and clock)
- **Shows:** The Activity section under the bug's form: a comment, then a change by Scooby Doo listing each
  field from what to what ("Status: New → Assigned"), then a later comment; the box to add one.

### Comments on a bug

- **Slice:** W19.S4
- **Date:** 2026-12-16
- **Image:** gallery/w19-comments.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers and clock)
- **Shows:** A Comments section under the bug's form: two comments oldest first, each with who wrote it and
  how long ago, the text keeping its line break; the box to add one, its Comment button off while empty.

### Who filed a bug, and when it last changed

- **Slice:** W19.S2
- **Date:** 2026-12-16
- **Image:** gallery/w19-bug-story.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers and clock)
- **Shows:** "Filed 13 Nov 2026 by Scooby Doo · Changed 2 days ago" under the bug's heading; the list has a
  Changed column, sorted newest first at one click.

### Keyboard shortcuts, listed with ?

- **Slice:** W18.S6
- **Date:** 2026-12-16
- **Image:** gallery/w18-shortcuts.png
- **App version:** `390d67e`, the jar on this machine with the dev seed
- **Shows:** The dialog `?` opens over the bug list: the eight shortcuts, focus on Close.

### Keyboard shortcuts told of on the bug list

- **Slice:** W18.S5
- **Date:** 2026-12-16
- **Image:** gallery/w18-shortcuts-hint.png
- **App version:** HEAD (the approved picture of the visual check, dark theme, fixed API answers)
- **Shows:** "Press ? for keyboard shortcuts" under the list; `?` opens the list of shortcuts.

### The report template on a new bug

- **Slice:** W18.S4
- **Date:** 2026-12-16
- **Image:** gallery/w18-report-template.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The long description's placeholder, the report template, and "Use the report template" above
  it.

### Saved views on the bug list

- **Slice:** W18.S3
- **Date:** 2026-12-16
- **Image:** gallery/w18-saved-views.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers, on a fixed day)
- **Shows:** The "Saved views" choice and "Save this view" under the filters.

### Overdue bugs on the board

- **Slice:** W18.S2
- **Date:** 2026-12-16
- **Image:** gallery/w18-overdue.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers, on a fixed day)
- **Shows:** Bug #1, due on 1 December and still Assigned, marked "Overdue" on its card; the list marks its
  row the same way.

### "Assigned to me" on the bug list

- **Slice:** W18.S1
- **Date:** 2026-12-16
- **Image:** gallery/w18-assigned-to-me.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The new "Assigned to me" toggle beside the List / Board switch; pressed, it shows only the
  signed-in person's bugs.

### Lanes live on Cloudflare

- **Slice:** W17.S5
- **Date:** 2026-12-16
- **Image:** gallery/w17-lanes-on-cloudflare.png
- **App version:** `a79ecf3`, live at https://lanes.tomtarpeydev.workers.dev/
- **Shows:** The live app's root address, sent to the sign-in page by the Worker that serves the app and the
  API together on the Hono back end, with D1. No data shown: the live database has no seed.

### Lanes

- **Slice:** W13.S6
- **Date:** 2026-12-16
- **Image:** gallery/w13-lanes.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The bug list under the new name and logo.

### Moving cards on the board

- **Slice:** W13.S5
- **Date:** 2026-12-16
- **Image:** gallery/w13-board-move.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The board, each card with its Move button; cards can also be dragged between columns.

### Add 5 more rows

- **Slice:** W13.S4
- **Date:** 2026-12-16
- **Image:** gallery/w13-more-rows.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** Bulk add, with "Add 5 more rows" beside Save.

### Percent complete as a slider

- **Slice:** W13.S3
- **Date:** 2026-12-16
- **Image:** gallery/w13-percent-slider.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The bug form's side card, with the percent slider beside its box.

### Drop a file on the attachments panel

- **Slice:** W13.S2
- **Date:** 2026-12-16
- **Image:** gallery/w13-drop-zone.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The bug form with the dashed panel under the attachments.

### The search box

- **Slice:** W13.S1
- **Date:** 2026-12-16
- **Image:** gallery/w13-search.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The search box over the filters, which no longer have a text box.

### The board

- **Slice:** W12.S2
- **Date:** 2026-12-14
- **Image:** gallery/w12-board.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The bug list as a board: a column for each status with its count, a card for each bug, the sort control above and the paging below.

### The board in the dark theme

- **Slice:** W12.S2
- **Date:** 2026-12-14
- **Image:** gallery/w12-board-dark.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The same board on the dark surfaces.

### The board on a phone

- **Slice:** W12.S2
- **Date:** 2026-12-14
- **Image:** gallery/w12-board-phone.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** One column: the statuses in order down the page.

### The List / Board switch

- **Slice:** W12.S1
- **Date:** 2026-12-14
- **Image:** gallery/w12-view-switch.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The bug list with the switch beside "New bug", List pressed.

### Sign in in the dark theme

- **Slice:** W11.S10
- **Date:** 2026-12-14
- **Image:** gallery/w11-login-dark.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The sign-in card on the dark page.

### Create an account in the dark theme

- **Slice:** W11.S10
- **Date:** 2026-12-14
- **Image:** gallery/w11-register-dark.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** Step 1 of 2 in the dark theme.

### New bug in the dark theme

- **Slice:** W11.S10
- **Date:** 2026-12-14
- **Image:** gallery/w11-add-bug-dark.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The empty bug form in the dark theme.

### Bulk add in the dark theme

- **Slice:** W11.S10
- **Date:** 2026-12-14
- **Image:** gallery/w11-bulk-add-dark.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** Five rows in the dark theme.

### Administer in the dark theme

- **Slice:** W11.S10
- **Date:** 2026-12-14
- **Image:** gallery/w11-admin-dark.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** People and Components in the dark theme.

### Not found in the dark theme

- **Slice:** W11.S10
- **Date:** 2026-12-14
- **Image:** gallery/w11-not-found-dark.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The not-found screen in the dark theme.

### The bug list in the dark theme

- **Slice:** W11.S9
- **Date:** 2026-12-14
- **Image:** gallery/w11-bug-list-dark.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The same list on the dark surfaces, with the pills in their dark colours.

### The bug form in the dark theme

- **Slice:** W11.S9
- **Date:** 2026-12-14
- **Image:** gallery/w11-bug-form-dark.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The two cards and the segmented status control in the dark theme.

### Not found in Daylight

- **Slice:** W11.S9
- **Date:** 2026-12-14
- **Image:** gallery/w11-not-found.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The faint 404, the title, and the button back to the bug list.

### Bulk add in Daylight

- **Slice:** W11.S8
- **Date:** 2026-12-14
- **Image:** gallery/w11-bulk-add.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The title with its line of help, five numbered rows in the table card, and Save.

### Administer in Daylight

- **Slice:** W11.S8
- **Date:** 2026-12-14
- **Image:** gallery/w11-administer.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** People at full width, then Components, each with its own "Save changes".

### The bug form in Daylight

- **Slice:** W11.S7
- **Date:** 2026-12-14
- **Image:** gallery/w11-bug-form.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The two cards, the line back to Bugs with the bug's number and date, status as a
  segmented control, and the attachments.

### The bug form in Daylight on a phone

- **Slice:** W11.S7
- **Date:** 2026-12-14
- **Image:** gallery/w11-bug-form-phone.png
- **App version:** HEAD (the approved picture of the visual check, 375 px wide)
- **Shows:** The cards stacked, every control the full width.

### The bug list in Daylight

- **Slice:** W11.S6
- **Date:** 2026-12-14
- **Image:** gallery/w11-bug-list.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The title with the count and "New bug", the filters card, and the table with pills,
  the description as the link, select-all, and "Bulk edit" with the paging underneath.

### The bug list in Daylight on a phone

- **Slice:** W11.S6
- **Date:** 2026-12-14
- **Image:** gallery/w11-bug-list-phone.png
- **App version:** HEAD (the approved picture of the visual check, 375 px wide)
- **Shows:** The filters wrap; the table scrolls sideways inside its card.

### Sign in

- **Slice:** W11.S5
- **Date:** 2026-12-14
- **Image:** gallery/w11-sign-in.png
- **App version:** HEAD (the approved picture of the visual check)
- **Shows:** The centred card under the logo, with the theme toggle; no header bar for someone not
  signed in.

### Create an account, step 1, on a phone

- **Slice:** W11.S5
- **Date:** 2026-12-14
- **Image:** gallery/w11-register-phone.png
- **App version:** HEAD (the approved picture of the visual check, 375 px wide)
- **Shows:** The step indicator, labels above their inputs, and the link back to Sign in.

### The bug form with the shared pieces

- **Slice:** W11.S4
- **Date:** 2026-12-14
- **Image:** gallery/w11-pieces-edit-bug.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** Daylight's inputs, the primary and secondary buttons, the focus ring and the screen
  title, on the form's old layout (rebuilt in W11.S7).

### Administer with the shared pieces

- **Slice:** W11.S4
- **Date:** 2026-12-14
- **Image:** gallery/w11-pieces-admin.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** Tables as cards with a quiet header row, inputs sharing the table's width.

### The dark theme on the bug list

- **Slice:** W11.S3
- **Date:** 2026-12-14
- **Image:** gallery/w11-dark-bug-list.png
- **App version:** HEAD (the visual check's fixed API answers, dark theme chosen)
- **Shows:** The same screen with the dark values of the tokens, and the sun button that switches
  back. Native tick-boxes, selects and buttons are dark too.

### The new app shell on the bug list

- **Slice:** W11.S2
- **Date:** 2026-12-14
- **Image:** gallery/w11-shell-bug-list.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** Daylight's header: logo, the menu of three with Bugs current, the avatar, name and
  Log out. The list under it is still the old layout.

### The new app shell on a phone

- **Slice:** W11.S2
- **Date:** 2026-12-14
- **Image:** gallery/w11-shell-bug-list-phone.png
- **App version:** HEAD (the approved picture of the visual check, 375 px wide)
- **Shows:** The header wraps: logo and menu, then the account line.

### The bug list in Daylight's colours, before its layout changes

- **Slice:** W11.S1
- **Date:** 2026-12-14
- **Image:** gallery/w11-tokens-bug-list.png
- **App version:** HEAD (the approved picture of the visual check, fixed API answers)
- **Shows:** The old layout drawn with the new tokens and the Inter typeface: the half-way state
  between the original's look and Daylight.

### Daylight: the bug list

- **Slice:** W10.S2
- **Date:** 2026-12-14
- **Image:** gallery/w10-daylight-list.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** The table view, with the List / Board switch, the filter bar and the theme toggle (a moon) beside the avatar.

### Daylight: the bug list, dark

- **Slice:** W10.S2
- **Date:** 2026-12-14
- **Image:** gallery/w10-daylight-list-dark.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** The dark theme of the same screen: near-black page, slate cards, the pills in deep tints.

### Daylight: the bug list as a board

- **Slice:** W10.S2
- **Date:** 2026-12-14
- **Image:** gallery/w10-daylight-board.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** The same bugs as columns by status; the header and filters stay where they are.

### Daylight: the bug list as a board, dark

- **Slice:** W10.S2
- **Date:** 2026-12-14
- **Image:** gallery/w10-daylight-board-dark.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** The dark theme of the same screen: near-black page, slate cards, the pills in deep tints.

### Daylight: the bug form

- **Slice:** W10.S2
- **Date:** 2026-12-14
- **Image:** gallery/w10-daylight-bug.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** Descriptions and attachments on the left; status, priority, component, owner, due date and percent complete in a side panel.

### Daylight: the bug form, dark

- **Slice:** W10.S2
- **Date:** 2026-12-14
- **Image:** gallery/w10-daylight-bug-dark.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** The dark theme of the same screen: near-black page, slate cards, the pills in deep tints.

### Daylight: Bulk add

- **Slice:** W10.S2
- **Date:** 2026-12-14
- **Image:** gallery/w10-daylight-bulk.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** Five rows, two filled in; the save button counts the bugs.

### Daylight: Bulk add, dark

- **Slice:** W10.S2
- **Date:** 2026-12-14
- **Image:** gallery/w10-daylight-bulk-dark.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** The dark theme of the same screen: near-black page, slate cards, the pills in deep tints.

### Daylight: Administer

- **Slice:** W10.S2
- **Date:** 2026-12-14
- **Image:** gallery/w10-daylight-admin.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** People and Components side by side, edited in place, with a "New" row each.

### Daylight: Administer, dark

- **Slice:** W10.S2
- **Date:** 2026-12-14
- **Image:** gallery/w10-daylight-admin-dark.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** The dark theme of the same screen: near-black page, slate cards, the pills in deep tints.

### Daylight: Sign in

- **Slice:** W10.S2
- **Date:** 2026-12-14
- **Image:** gallery/w10-daylight-signin.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** A centred card; the theme toggle sits under it.

### Daylight: Sign in, dark

- **Slice:** W10.S2
- **Date:** 2026-12-14
- **Image:** gallery/w10-daylight-signin-dark.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** The dark theme of the same screen: near-black page, slate cards, the pills in deep tints.

### Daylight: Register, step 1

- **Slice:** W10.S2
- **Date:** 2026-12-14
- **Image:** gallery/w10-daylight-register.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** Step 1 of 2 with a validation message under the username.

### Daylight: Register, step 1, dark

- **Slice:** W10.S2
- **Date:** 2026-12-14
- **Image:** gallery/w10-daylight-register-dark.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** The dark theme of the same screen: near-black page, slate cards, the pills in deep tints.

### Daylight: Not found

- **Slice:** W10.S2
- **Date:** 2026-12-14
- **Image:** gallery/w10-daylight-notfound.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** The 404 page inside the app's shell.

### Daylight: Not found, dark

- **Slice:** W10.S2
- **Date:** 2026-12-14
- **Image:** gallery/w10-daylight-notfound-dark.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** The dark theme of the same screen: near-black page, slate cards, the pills in deep tints.

### Direction 01, Daylight: a clean light table

- **Slice:** W10.S1
- **Date:** 2026-12-14
- **Image:** gallery/w10-explore-main.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** The direction that was chosen: top bar, filter buttons, status and priority pills.

### Direction 02, Night Shift: dark and dense

- **Slice:** W10.S1
- **Date:** 2026-12-14
- **Image:** gallery/w10-explore-night-shift.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** A sidebar and a dense list grouped by status, keyboard-first.

### Direction 03, Board: kanban by status

- **Slice:** W10.S1
- **Date:** 2026-12-14
- **Image:** gallery/w10-explore-board.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** Columns by status with a card per bug; the idea kept as Daylight's Board view.

### Direction 04, Inbox: list and detail

- **Slice:** W10.S1
- **Date:** 2026-12-14
- **Image:** gallery/w10-explore-inbox.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** The list on the left and the selected bug on the right.

### Direction 05, Overview: a dashboard home

- **Slice:** W10.S1
- **Date:** 2026-12-14
- **Image:** gallery/w10-explore-overview.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** Counts, bars by status and component, and a "needs attention" list.

### Direction 06, Cards: friendly and rounded

- **Slice:** W10.S1
- **Date:** 2026-12-14
- **Image:** gallery/w10-explore-cards.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** Warm colours and one card per bug.

### Direction 07, Console: monospace

- **Slice:** W10.S1
- **Date:** 2026-12-14
- **Image:** gallery/w10-explore-console.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** A terminal feel with a typed filter line.

### Direction 08, Editorial: big type

- **Slice:** W10.S1
- **Date:** 2026-12-14
- **Image:** gallery/w10-explore-editorial.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** Almost no chrome and one blue accent.

### Direction 09, Bug page: the form rethought

- **Slice:** W10.S1
- **Date:** 2026-12-14
- **Image:** gallery/w10-explore-bug-page.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** Descriptions on the left, the other fields in a side panel; kept for Daylight's bug form.

### Direction 10, Sign in: a split screen

- **Slice:** W10.S1
- **Date:** 2026-12-14
- **Image:** gallery/w10-explore-sign-in.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** A drawn bug and a tagline beside the form.

### Colour scheme A, Moss

- **Slice:** W10.S1
- **Date:** 2026-12-14
- **Image:** gallery/w10-explore-colour-moss.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** The original green, grown up, in light and dark.

### Colour scheme B, Indigo ink

- **Slice:** W10.S1
- **Date:** 2026-12-14
- **Image:** gallery/w10-explore-colour-indigo.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** The scheme that was chosen with Daylight.

### Colour scheme C, Graphite and amber

- **Slice:** W10.S1
- **Date:** 2026-12-14
- **Image:** gallery/w10-explore-colour-graphite.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** Neutral greys with one warm accent.

### Colour scheme D, Lagoon teal

- **Slice:** W10.S1
- **Date:** 2026-12-14
- **Image:** gallery/w10-explore-colour-lagoon.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** A fresh blue-green.

### Colour scheme E, Plum and coral

- **Slice:** W10.S1
- **Date:** 2026-12-14
- **Image:** gallery/w10-explore-colour-plum.jpg
- **App version:** Design mock-up (no app code)
- **Shows:** Deep purple by day, coral by night.

### The React app on a phone: the admin page at 375 px

- **Slice:** W8.S8
- **Date:** 2026-12-13
- **Image:** gallery/w8-react-phone.jpg
- **App version:** HEAD (W8.S8): `vite preview` at `/examples/app/admin/people`, 375 px wide (shown at 2×),
  the jar on :8080, signed in as scooby
- **Shows:** the people table scrolled sideways inside its own box while the page fits the screen; the
  narrow components table needs no scrolling.

### The React app's registration, step two

- **Slice:** W8.S7
- **Date:** 2026-12-13
- **Image:** gallery/w8-react-register.jpg
- **App version:** HEAD (W8.S7): Vite's dev server at `/examples/app/register`, the jar on :8080
- **Shows:** after step one (Velma Dinkley, a free username), "Create Account" with passwords that differ:
  the pages' message, the confirmation flagged, both boxes emptied, as the pages never show passwords back.

### The React app's admin page: people

- **Slice:** W8.S6
- **Date:** 2026-12-13
- **Image:** gallery/w8-react-people.jpg
- **App version:** HEAD (W8.S6): Vite's dev server at `/examples/app/admin/people`, the jar on :8080,
  signed in as scooby
- **Shows:** the people form above the components form, after Save with shaggy's first name emptied and a
  new person without a password: the pages' two messages, both fields marked, and the page grown to the
  right as the pages' does (the header staying 775 px wide).

### The React app's admin page: components

- **Slice:** W8.S5
- **Date:** 2026-12-13
- **Image:** gallery/w8-react-components.jpg
- **App version:** HEAD (W8.S5): Vite's dev server at `/examples/app/admin/components`, the jar on :8080,
  signed in as scooby
- **Shows:** the components form after Save with one name emptied and "UI" in the new row: the pages'
  two messages ("required" first), both names marked, component 4's delete box still ticked, nothing
  saved.

### The React app's bulk page, refusing two rows

- **Slice:** W8.S4
- **Date:** 2026-12-13
- **Image:** gallery/w8-react-bulk.jpg
- **App version:** HEAD (W8.S4): Vite's dev server at `/examples/app/bugs/bulk`, the jar on :8080, signed in
  as scooby
- **Shows:** Bulk Add's five rows after Save with two half-filled: the bulk page's messages in its order
  (by column name, "required" first), each empty or short cell marked in its own row, the blank rows
  skipped.

### The React app's bug form with an attachment

- **Slice:** W8.S3
- **Date:** 2026-12-13
- **Image:** gallery/w8-react-attachments.jpg
- **App version:** HEAD (W8.S3): Vite's dev server at `/examples/app/bugs/8`, the jar on :8080, signed in as
  scooby; bug 8 was filed by the end-to-end test with a text file
- **Shows:** the attachment as the pages list it, "trace.txt (38 bytes) - " and the first 30 bytes as the
  download link, and the picker, empty again after the save.

### The React app's bug form, refusing a percentage and a blank description

- **Slice:** W8.S2
- **Date:** 2026-12-13
- **Image:** gallery/w8-react-bug-form.jpg
- **App version:** HEAD (W8.S2): Vite's dev server at `/examples/app/bugs/3`, the jar on :8080, signed in as
  scooby through the app's login page
- **Shows:** bug 3 in the pages' form layout, after Save with 150 % and an empty long description: the
  pages' two messages above the form, both fields marked, nothing sent.

### The React app's bug list, sorted by priority

- **Slice:** W8.S1
- **Date:** 2026-12-13
- **Image:** gallery/w8-react-bug-list.jpg
- **App version:** HEAD (W8.S1): Vite's dev server at `/examples/app/bugs?sort=priority`, the jar on :8080,
  signed in as scooby through the app's login page
- **Shows:** the pages' columns and table style (BHV-017), sorted by priority (the arrow on the heading),
  the filters above, the count and pager below, and the boxes for a bulk edit.

### The React app's login page, refusing a wrong password

- **Slice:** W7.S5
- **Date:** 2026-12-13
- **Image:** gallery/w7-react-login.jpg
- **App version:** HEAD (W7.S5): Vite's dev server at `/examples/app/`, the jar on :8080
- **Shows:** `/examples/app/bugs` sent someone not signed in to the login page, which remembers where they were
  going; a wrong password gets the API's one message (DEV-037) above the form.

### The React app's shell, beside the pages' look

- **Slice:** W7.S4
- **Date:** 2026-12-13
- **Image:** gallery/w7-react-shell.jpg
- **App version:** HEAD (W7.S4): Vite's dev server at `/examples/app/`, the jar on :8080, logged in as scooby
  through the login page
- **Shows:** the app's own header, menu and footer, drawn from design tokens taken from the original's
  stylesheet: the same bug image, greens, panel and greeting. The page is a placeholder that links to the
  working Bug List page until Wave 8.

### Swagger UI: a write sent with "Try it out"

- **Slice:** W6.S8
- **Date:** 2026-12-13
- **Image:** gallery/w6-swagger-ui-try-write.jpg
- **App version:** HEAD (W6.S8), freshly seeded, logged in as scooby through `POST /api/v1/auth/login`
- **Shows:** `POST /api/v1/components` run from Swagger UI with its example body: the curl now carries the `X-XSRF-TOKEN` header Swagger UI read from the cookie, and the answer is 201 with the new component and its `Location`. Until W6.S8 every write tried here was refused (403). The "Undocumented" beside 201 is the contract still listing 200; W6.S9's contract tests fix it. Taken with `scripts/GalleryShot.java`.

### Swagger UI: a request tried with the login session

- **Slice:** W6.S3
- **Date:** 2026-12-12
- **Image:** gallery/w6-swagger-ui-try-bugs.jpg
- **App version:** HEAD (W6.S3 follow-up), freshly seeded, logged in as scooby through the login page
- **Shows:** `GET /api/v1/bugs` run from Swagger UI with "Execute": the curl and request address, the 200, and the first page of bugs as `BugSummaryDto` JSON (the seed's first bug, its component and owner, the open date as an instant, no due date). Taken with `scripts/GalleryShot.java`.

### Swagger UI: the API's endpoints

- **Slice:** W6.S3
- **Date:** 2026-12-12
- **Image:** gallery/w6-swagger-ui-endpoints.jpg
- **App version:** HEAD (W6.S3 follow-up), freshly seeded, not logged in (the page and the contract are public)
- **Shows:** `/examples/api-docs`: "Bugzooky API v1" from the OpenAPI contract, with its endpoints under named sections (API, Bugs, Reference data). The API's first visible screen: until now it could only be read as JSON. Taken with `scripts/GalleryShot.java`.

### Bug list with the source viewer retired

- **Slice:** W3.S12
- **Date:** 2026-12-11
- **Image:** gallery/w3-footer-no-viewer.jpg
- **App version:** HEAD (W3.S12), freshly seeded, logged in as scooby
- **Shows:** The footer is just "Built on Stripes": no "View this JSP" link and no source-file menu on any page, the registration JSP included (DEV-003). The viewer's addresses are not found.

### Admin page with a password for new people

- **Slice:** W3.S10
- **Date:** 2026-12-11
- **Image:** gallery/w3-admin-people.jpg
- **App version:** HEAD (W3.S10), freshly seeded, logged in as scooby
- **Shows:** The people form has a Password column with a box on the new row only (DEV-009, BUG-009); an existing person's password is never shown or set here. The page is all Spring now: the footer's source list no longer offers `AdministerBugzooky.jsp`, and there is no "View this JSP" link (DEV-021).

### Bug form keeping a deleted component

- **Slice:** W3.S6
- **Date:** 2026-12-11
- **Image:** gallery/w3-deleted-component-kept.jpg
- **App version:** HEAD (W3.S6), freshly seeded, then Component 2 deleted on the admin page
- **Shows:** Bug 1's edit form still selects "Component 2" after it was deleted, and saving keeps it (DEV-015, BUG-024). The original selected nothing here, so the browser showed and saved "Component 0". The add form no longer offers Component 2.

### Add bug form on Spring MVC

- **Slice:** W3.S5
- **Date:** 2026-12-11
- **Image:** gallery/w3-bug-form-spring.jpg
- **App version:** HEAD (W3.S5), freshly seeded
- **Shows:** The add form served by Spring MVC and Thymeleaf. Compare it with `w2-add-bug.jpg`: status New is now checked (DEV-014, BUG-022), and the footer has no "View this JSP" link (DEV-021). Saving still goes to Stripes until W3.S6.

### Bug list on Spring MVC

- **Slice:** W3.S4
- **Date:** 2026-12-11
- **Image:** gallery/w3-bug-list-spring.jpg
- **App version:** HEAD (W3.S4), freshly seeded
- **Shows:** The first page served by Spring MVC and Thymeleaf instead of a JSP. Compare it with the legacy bug list below: the same page, except that the footer has no "View this JSP" link, as there is no JSP behind it any more (DEV-021).

### Source viewer

- **Slice:** W2.S3 (full gallery sweep)
- **Date:** 2026-12-10
- **Image:** gallery/w2-source-viewer.jpg
- **App version:** HEAD (W2.S3), freshly seeded
- **Shows:** `Bug.java` as the footer's "view other source files" menu shows it: plain text, no page layout, login required (BHV-045). The whole feature is retired in W3.S12 (DEV-003).

### Edit bug with attachments

- **Slice:** W2.S3 (full gallery sweep)
- **Date:** 2026-12-10
- **Image:** gallery/w2-edit-bug-attachments.jpg
- **App version:** HEAD (W2.S3), freshly seeded
- **Shows:** Bug 2 with a text file and a binary one. A text file shows its first 30 bytes as a preview and a binary file shows "[Binary File]"; each links to its download (BHV-028). The pane can't attach files, so the two files were uploaded with curl, using the same request the form sends.

### Bulk save errors

- **Slice:** W2.S3 (full gallery sweep)
- **Date:** 2026-12-10
- **Image:** gallery/w2-bulk-errors.jpg
- **App version:** HEAD (W2.S3), freshly seeded
- **Shows:** One row filled in badly. The bulk form is stricter than the single one: component, owner and priority are required and the long description needs at least 25 characters (BHV-034). The blank rows were dropped silently (BHV-035).

### Bulk Add

- **Slice:** W2.S3 (full gallery sweep)
- **Date:** 2026-12-10
- **Image:** gallery/w2-bulk-add.jpg
- **App version:** HEAD (W2.S3), freshly seeded
- **Shows:** The "Bulk Add" link opens five blank rows with no ID column values (BHV-033). Bugs saved from here get no open date and no status (BHV-036).

### Bulk Edit

- **Slice:** W2.S3 (full gallery sweep)
- **Date:** 2026-12-10
- **Image:** gallery/w2-bulk-edit.jpg
- **App version:** HEAD (W2.S3), freshly seeded
- **Shows:** Bugs 1 and 3 ticked on the list and opened together: one editable row each (BHV-033).

### Bug list: Bulk Edit with nothing ticked

- **Slice:** W2.S3 (full gallery sweep)
- **Date:** 2026-12-10
- **Image:** gallery/w2-bug-list-no-selection.jpg
- **App version:** HEAD (W2.S3), freshly seeded
- **Shows:** "You must select at least one bug to edit." above the unchanged list (BHV-019). Also the seed bugs and owners as a fresh start shows them.

### Add bug: required fields

- **Slice:** W2.S3 (full gallery sweep)
- **Date:** 2026-12-10
- **Image:** gallery/w2-add-bug-errors.jpg
- **App version:** HEAD (W2.S3), freshly seeded
- **Shows:** Saving the blank form: both descriptions are required, listed at the top and flagged next to their fields (BHV-023, BHV-043).

### Add bug

- **Slice:** W2.S3 (full gallery sweep)
- **Date:** 2026-12-10
- **Image:** gallery/w2-add-bug.jpg
- **App version:** HEAD (W2.S3), freshly seeded
- **Shows:** The blank form: priority defaults to Medium, but **no status is selected**, so a bug saved as offered has none (BHV-020, BUG-022).

### Register: passwords don't match

- **Slice:** W2.S3 (full gallery sweep)
- **Date:** 2026-12-10
- **Image:** gallery/w2-register-mismatch.jpg
- **App version:** HEAD (W2.S3), freshly seeded
- **Shows:** Step 2 with different passwords: "The Passwords entered did not match." in the error list and the confirm field flagged (BHV-011).

### Register, step 2

- **Slice:** W2.S3 (full gallery sweep)
- **Date:** 2026-12-10
- **Image:** gallery/w2-register-step2.jpg
- **App version:** HEAD (W2.S3), freshly seeded
- **Shows:** The wizard carries step 1's values (BHV-013) and greets the person by first name before asking for a password twice.

### Register, step 1

- **Slice:** W2.S3 (full gallery sweep)
- **Date:** 2026-12-10
- **Image:** gallery/w2-register-step1.jpg
- **App version:** HEAD (W2.S3), freshly seeded
- **Shows:** First name, last name and username. A taken username is refused here, before the password step (BHV-010).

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
