/**
 * Asynchronous cards: a card (`data-async-card`, with an `id`) whose form (`data-async-form`) is submitted without
 * leaving the page, the card being replaced by the HTML the action answers. A button `data-async-delete="<url>"`
 * inside the card sends a DELETE to that URL and replaces the card the same way; inside a modal, it waits for the
 * modal to be hidden first.
 *
 * After the replacement, the button given by `data-async-flash` (the id of the submit button) is coloured for a while:
 * green when the action succeeded, red otherwise. The listeners are set on the document, so that the cards replaced
 * keep working.
 */
import {blockWithSpinner, classTransition, csrfToken, fetchWithCsrf} from '@lib/dom';

/** How long, in milliseconds, the submit button shows the outcome of the action. */
const FLASH_DURATION = 3000;

/**
 * Sends a request on behalf of a card, and replaces the card by the HTML answered.
 *
 * @param card the card
 * @param url the URL of the action
 * @param method the HTTP method
 * @param body the form data, if any
 */
async function replaceCard(card: HTMLElement, url: string, method: string, body?: FormData): Promise<void> {
  const flashId = card.dataset.asyncFlash;
  const overlay = blockWithSpinner(card);
  try {
    const response = await fetchWithCsrf(url, method, csrfToken(card), body);
    card.outerHTML = await response.text();
    if (flashId !== undefined) {
      classTransition(document.getElementById(flashId), response.ok ? 'btn-success' : 'btn-danger', FLASH_DURATION);
    }
  } catch {
    overlay.remove();
  }
}

/**
 * Submits the asynchronous forms in place.
 *
 * @param event the submit event
 */
function onSubmit(event: SubmitEvent): void {
  const form = event.target;
  if (!(form instanceof HTMLFormElement) || !form.matches('[data-async-form]')) return;
  const card = form.closest<HTMLElement>('[data-async-card]');
  if (card === null) return;
  event.preventDefault();
  void replaceCard(card, form.action, form.method.toUpperCase(), new FormData(form));
}

/**
 * Sends the DELETE of the delete buttons, once their modal (if any) is hidden.
 *
 * @param event the click event
 */
function onClick(event: MouseEvent): void {
  const target = event.target;
  if (!(target instanceof Element)) return;
  const button = target.closest<HTMLElement>('[data-async-delete]');
  const card = button?.closest<HTMLElement>('[data-async-card]');
  if (button === null || button === undefined || card === null || card === undefined) return;
  const url = button.dataset.asyncDelete ?? '';
  const modal = button.closest<HTMLElement>('.modal');
  if (modal === null) {
    void replaceCard(card, url, 'DELETE');
  } else {
    modal.addEventListener('hidden.bs.modal', () => void replaceCard(card, url, 'DELETE'), {once: true});
  }
}

/** Installs the listeners of the asynchronous cards on the document. */
export function initAsyncCards(): void {
  document.addEventListener('submit', onSubmit);
  document.addEventListener('click', onClick);
}
