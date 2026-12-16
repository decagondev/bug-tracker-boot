# Design: Daylight

The look the app is being rebuilt in, decided in Wave 10 and built in Waves 11 and 12. This page is
the specification: the colours, type and components, what each screen looks like, and what changes
from the look the app had on 2026-12-14 (the original Stripes demo's, kept on purpose until now).

The app is called **Lanes** (W13.S6, chosen 2026-12-16), with a logo of three lanes, like a board's columns;
"Bugzooky" was its working name and is still the name of the original and of this repository. The app writes
the name and draws the logo in one place, `frontend/src/brand/`.

## Where the designs are

- **Pictures:** the [gallery](gallery.md), Wave 10: every Daylight screen in light and dark, and the
  ten directions and five colour schemes that were considered.
- **Mock-up pages:** static HTML in [`design/mockups/`](design/mockups/), one page per screen and
  theme, linked to each other. Open [`daylight-list.html`](design/mockups/daylight-list.html) in a
  browser and click through. They are the reference for spacing, sizes and colours: copy values from
  them, not from the pictures.
- **Design canvas:** the working canvas the mock-ups were drawn on is private to the product owner;
  everything decided there is recorded here.

## How Daylight was chosen (W10.S1)

Ten directions were mocked up on the bug list, the form and the sign-in page, with five colour
schemes beside them.

| # | Direction | Outcome |
|---|---|---|
| 01 | Daylight: a clean light table with a top bar and pills | **Chosen** as the look and feel |
| 02 | Night Shift: dark, dense, keyboard-first | Not taken; a dark theme is part of Daylight instead |
| 03 | Board: kanban columns by status | **Kept as a view**: the bug list can be shown as a board |
| 04 | Inbox: list and detail side by side | Not taken |
| 05 | Overview: a dashboard home | Not taken |
| 06 | Cards: friendly and rounded | Not taken |
| 07 | Console: monospace | Not taken |
| 08 | Editorial: big type, almost no chrome | Not taken |
| 09 | Bug page: the form in two columns | **Kept** as the layout of Daylight's bug form |
| 10 | Sign in: a split screen with a tagline | Not taken; Daylight's sign-in is a centred card |

Colour schemes: A Moss, **B Indigo ink (chosen)**, C Graphite and amber, D Lagoon teal, E Plum and
coral.

## Principles

1. **One look, two themes.** Light and dark are the same layout with different colour values. No
   screen is designed for one theme only.
2. **The table is the default; the board is a view of the same list.** Filters, sorting and
   selection belong to the list, not to the view.
3. **Behaviour stays.** Every rule the app enforces today (validation, who can do what, what a save
   does) is unchanged. Only the look and the on-screen wording change, and each wording change is a
   recorded deviation (see [What changes from the old look](#what-changes-from-the-old-look)).
4. **Accessible as drawn.** Text contrast of at least 4.5:1 in both themes, targets at least 40 px,
   everything reachable by keyboard, status never shown by colour alone (every pill has its word).

## Colour

Every colour is a design token with a light and a dark value. Components use the token, never a hex
value. The names below are the ones the app's stylesheet uses from W11.S1 (`--bz-…`).

| Token | Used for | Light | Dark |
|---|---|---|---|
| `page` | The page behind everything | `#f6f7fb` | `#0f1117` |
| `surface` | Header, cards, tables, inputs | `#ffffff` | `#181b25` |
| `surface-subtle` | Table header row | `#fafbfe` | `#1d2130` |
| `surface-sunken` | Board columns | `#eceef6` | `#12151e` |
| `track` | The List / Board switch's track | `#e9ebf3` | `#090b10` |
| `border` | Card and header edges | `#e6e8f0` | `#2a2e3d` |
| `border-strong` | Input and secondary-button edges | `#d5d8e4` | `#343a4d` |
| `row-line` | Lines between table rows | `#eceef4` | `#242837` |
| `text` | Headings and body text | `#1c1f2e` | `#e8eaf2` |
| `text-label` | Field labels | `#3d4259` | `#c3c8d8` |
| `text-secondary` | Menu items, secondary cells | `#4a5068` | `#b3b9cc` |
| `text-muted` | Hints, counts, table headings | `#5b6177` | `#9aa1b8` |
| `accent` | Primary buttons, the logo tile, selected edges | `#4f46e5` | `#5b54ec` |
| `on-accent` | Text on the accent | `#ffffff` | `#ffffff` |
| `accent-tint` | The current menu item, selected chips, hover | `#eef0ff` | `#262b52` |
| `accent-ink` | Text on the tint | `#3730a3` | `#c7ceff` |
| `link` / `link-hover` | Links | `#4338ca` / `#312e81` | `#a5a6ff` / `#c7ceff` |
| `avatar` | Avatar circle (with `accent-ink` initials) | `#dfe3ff` | `#2f3566` |
| `danger` | Error text and the edge of a field in error | `#b42318` | `#ff8a80` |

Pills (background / text):

| Pill | Light | Dark |
|---|---|---|
| Priority Blocker | `#fde2e1` / `#8f1d18` | `#4a1c1a` / `#ffb9b3` |
| Priority Critical | `#ffe6cf` / `#8a3a06` | `#4a2a10` / `#ffc999` |
| Priority High | `#fdf0c2` / `#6f4d00` | `#453509` / `#ffe28a` |
| Priority Medium | `#e3e8f4` / `#33415c` | `#2a3145` / `#c3cde3` |
| Priority Low, Status Closed | `#eceef2` / `#4b5263` | `#2a2e3a` / `#b3b9c8` |
| Status New | `#e0e7ff` / `#3730a3` | `#262b52` / `#c7ceff` |
| Status Assigned | `#d9f0ff` / `#0b4a73` | `#12354d` / `#a9dcff` |
| Status Resolved | `#d8f3e2` / `#14532d` | `#14382a` / `#a6ecc3` |

## Type, spacing and shape

- **Typeface:** Inter, weights 400, 500, 600 and 700, served by the app itself (no third-party font
  host: the content security policy allows only the app's own origin). Fallback: `system-ui`.
- **Sizes:** page title 28 px / 700 with -0.02em tracking; section title 18 px / 700; body and inputs
  14 px; labels 13 px / 600; table headings 12 px / 600, upper case, 0.04em tracking; pills 12 px / 600.
- **Spacing:** a 4 px scale (4, 8, 12, 16, 20, 24, 32). Page padding 32 px; content at most 1160 px
  wide, centred.
- **Shape:** cards and tables 14 px radius; buttons and inputs 10 px; menu items 8 px; pills and
  avatars fully round.
- **Heights:** header 60 px; buttons and inputs 44 px; the view switch's buttons 38 px; the theme
  toggle 40 px.

## Components

| Component | Rules |
|---|---|
| Header | Logo tile and name, the menu (Bugs, Bulk add, Administer; the current one on `accent-tint`), then the theme toggle, the avatar with the person's name, and Log out. Wraps on narrow screens. |
| Theme toggle | An icon button with no border: a moon in the light theme, a sun in the dark theme. Its accessible name says which theme it switches to. |
| Primary button | `accent` background, `on-accent` text, one per group of actions. |
| Secondary button | `surface` background, `border-strong` edge, `text` colour. |
| Input, select, textarea | `surface`, `border-strong` edge, 44 px high; a visible label above; in error, a `danger` edge and the message under the field. |
| Pill | The word on its tint. Priority and status each have their own set. |
| Card | `surface`, `border` edge, 14 px radius. Holds forms, tables and panels. |
| Table | A card with a `surface-subtle` header row and `row-line` between rows; scrolls sideways inside its card when the screen is narrower than the table. |
| View switch | Two buttons (List, Board) on a `track`; the current one is a raised `surface` button. |
| Board column | `surface-sunken`, the status as a pill with the count, then the cards, then "Add a bug". |
| Bug card | Priority pill and ID, the short description (a link to the bug), then component, date opened and the owner's initials. |
| Message | Success and information messages in a card-coloured banner; errors as a list with `danger` text. |

## Screens

| Screen | Mock-up | Notes |
|---|---|---|
| Bug list (table) | [`daylight-list.html`](design/mockups/daylight-list.html) | Select-all and per-row tick-boxes stay (for Bulk add's edit mode). Column headings still sort. |
| Bug list (board) | [`daylight-board.html`](design/mockups/daylight-board.html) | Columns New, Assigned, Resolved, Closed. Same filters as the table. Built in Wave 12. |
| Bug form (add and edit) | [`daylight-bug.html`](design/mockups/daylight-bug.html) | Status is a segmented control (a radio group). Attachments list name, size and preview as today. |
| Bulk add | [`daylight-bulk.html`](design/mockups/daylight-bulk.html) | Five rows as today. |
| Administer | [`daylight-admin.html`](design/mockups/daylight-admin.html) | People and Components side by side; stacked on narrow screens. As built (W11.S8): stacked at every width, people first: seven columns of boxes need the page's whole width. |
| Sign in | [`daylight-signin.html`](design/mockups/daylight-signin.html) | Centred card, no menu. |
| Register | [`daylight-register.html`](design/mockups/daylight-register.html) | Two steps as today, with a step indicator. |
| Not found | [`daylight-notfound.html`](design/mockups/daylight-notfound.html) | Inside the shell, with a link to the bug list. |

Each has a `-dark` twin in the same folder.

As built in Wave 11, three things differ from the mock-ups, each for the reason given in its slice's
devlog entry: the bug list's filters are the form they were (tick-boxes, two lists, a text box), restyled
as a card, not a row of drop-down chips with a search box; Administer is stacked; and Bulk add has no
"Add 5 more rows" and a plain "Save". Wave 13 added the search box (W13.S1) and "Add 5 more rows"
(W13.S4); the filters stay a card under the search box.

## Dark theme

- The first visit follows the device's setting (`prefers-color-scheme`).
- The toggle switches at once, with no reload, and the choice is remembered in the browser
  (`localStorage`), so it holds across pages and visits. It is a preference of the browser, not of
  the account.
- The theme is applied before the first paint, so a dark-theme visitor never sees a light flash.
- Native controls (select lists, tick-boxes, the date field) follow the theme (`color-scheme`).

## Board view

- The List / Board switch sits beside the page's buttons. The choice is kept in the address
  (`?view=board`), so it survives a reload and can be shared as a link.
- The board shows the bugs the list would show: the same filters and the same sort within a column.
- As built (Wave 12): a card has the priority, the ID, the description, the component, the open
  date and the owner's initials. Bugs with no status have a column of their own when there are
  any. A sort control sits over the board, since it has no headings to click, and the list's
  paging under it. Two columns below 900 px, one below 560 px.
- Cards are links to the bug form. Since W13.S5 a card can be dragged to another column, or moved
  by its Move button, to change the bug's status.

## What changes from the old look

The original's colours, fixed 777 px width, header image and page wording were kept through Wave 9
so that parity could be proven. From Wave 11 they are retired (ADR-020). Behaviour and the API are
not touched: the behaviour and API parity checks keep running.

Wording that changes on screen (each recorded as a deviation when its screen is rebuilt):

| Old | New |
|---|---|
| "bugzooky: stripes demo application" (header) | "Lanes" beside the logo tile (W13.S6; "Bugzooky" until then) |
| "Welcome: First Last \| Logout" | The avatar, the name, "Log out" |
| Menu: Bug List, Add Bug, Bulk Add, Administer | Menu: Bugs, Bulk add, Administer; "New bug" is a button on the bug list |
| Page titles: Bug List, Bulk Add/Edit Bugs, Administer Bugzooky, Login | Bugs, Bulk add, Administer, Sign in; the tab reads "Lanes - Bugs" |
| Field labels in title case ("Short Description", "Assigned To") | Sentence case ("Short description", "Assigned to") |
| Buttons "Save and Return", "Save and Add Another" | "Save and return", "Save and add another" |
| The footer | Removed |

Validation and error messages keep their current wording.

## Not in this design (later tickets)

Drawn in the mock-ups but not built in Waves 11 and 12; each is a slice of Wave 13:

- the search box on the bug list — built, W13.S1;
- dropping a file onto the attachments panel — built, W13.S2;
- percent complete as a slider — built, W13.S3 (beside its box, which keeps exact and empty values);
- "Add 5 more rows" on Bulk add — built, W13.S4;
- dragging a card between board columns — built, W13.S5 (with a Move button for the keyboard);
- a new product name and logo — built, W13.S6: "Lanes", with a logo of three lanes.

Until its slice is built, a control from this list is left out of the screen, not shown disabled.
