/**
 * The colour mode of the pages (Bootstrap 5.3 colour modes): the one of the operating system
 * (`prefers-color-scheme`), followed when it changes.
 */

/** The media query telling whether the system prefers a dark theme. */
const DARK_QUERY = '(prefers-color-scheme: dark)';

/**
 * Sets `data-bs-theme` on the root element from the preference of the system.
 *
 * @param dark true for the dark theme
 */
function applyTheme(dark: boolean): void {
  document.documentElement.dataset.bsTheme = dark ? 'dark' : 'light';
}

/** Applies the colour mode of the system, and follows its changes. */
export function initTheme(): void {
  const query = window.matchMedia(DARK_QUERY);
  applyTheme(query.matches);
  query.addEventListener('change', event => applyTheme(event.matches));
}
