/**
 * The product's name and logo, in this one place (W13.S6): the header, every page's title and the
 * sign-in pages take them from here, so a new name or logo is a change to this folder (and to
 * `index.html`'s first title, which a page replaces as soon as it is drawn).
 */
export const PRODUCT_NAME = 'Bugzooky';

/** A page's title in the browser's tab: "Bugzooky - Bugs". */
export function pageTitle(page: string): string {
  return `${PRODUCT_NAME} - ${page}`;
}
