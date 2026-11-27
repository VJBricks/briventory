/**
 * Helpers on the elements of a page, shared by the entrypoints.
 */

/** The name of the form field holding the CSRF token of Play (`helper.CSRF.formField`). */
const CSRF_FIELD = 'csrfToken';

/**
 * Covers an element with a translucent overlay and a spinner, while an asynchronous request is running.
 *
 * @param element the element to cover; it is positioned relatively so that the overlay fits it
 * @returns the overlay, to remove when the request is over (unless the element itself is replaced)
 */
export function blockWithSpinner(element: HTMLElement): HTMLElement {
  const overlay = document.createElement('div');
  overlay.className = 'spinner-overlay d-flex align-items-center justify-content-center';
  const spinner = document.createElement('div');
  spinner.className = 'spinner-border';
  spinner.setAttribute('role', 'status');
  const label = document.createElement('span');
  label.className = 'visually-hidden';
  label.textContent = document.documentElement.dataset.loadingLabel ?? '';
  spinner.append(label);
  overlay.append(spinner);
  element.classList.add('position-relative');
  element.append(overlay);
  return overlay;
}

/**
 * Adds a class to an element for a while, then removes it (e.g. to flash a button in green after a success).
 *
 * @param element the element, ignored when null
 * @param cssClass the class to add, then remove
 * @param duration the time, in milliseconds, the class stays
 */
export function classTransition(element: Element | null, cssClass: string, duration: number): void {
  if (element === null) return;
  element.classList.add(cssClass);
  window.setTimeout(() => element.classList.remove(cssClass), duration);
}

/**
 * Finds the CSRF token of Play rendered in, or around, an element (the hidden field of `helper.CSRF.formField`).
 *
 * @param scope the element in which the token is searched first; the whole document is searched afterwards
 * @returns the token, or an empty string when the page holds none
 */
export function csrfToken(scope: ParentNode): string {
  const selector = `input[name="${CSRF_FIELD}"]`;
  const field = scope.querySelector<HTMLInputElement>(selector) ?? document.querySelector<HTMLInputElement>(selector);
  return field?.value ?? '';
}

/**
 * Sends a request to the application with the CSRF token as header, as Play expects it for a request that is not a
 * form submission of the browser. The URL, read from the page, is resolved against the page and must stay on its
 * origin: the token is never sent elsewhere.
 *
 * @param url the URL of the action, absolute or relative to the page
 * @param method the HTTP method
 * @param token the CSRF token
 * @param body the body of the request, if any
 * @returns the response, or a rejected promise when the URL leaves the origin of the page
 */
export function fetchWithCsrf(url: string, method: string, token: string, body?: FormData): Promise<Response> {
  const target = new URL(url, window.location.href);
  if (target.origin !== window.location.origin) {
    return Promise.reject(new Error('Refused a request outside the origin of the page'));
  }
  return fetch(target, {
    method,
    body,
    credentials: 'same-origin',
    headers: {'Csrf-Token': token, 'X-Requested-With': 'fetch'}
  });
}
