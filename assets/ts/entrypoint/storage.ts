/**
 * The storage page: the filter form (`#storage-filter-form`, its action given by `data-containers-url`) loads the
 * matching containers into `#containers` when the page opens and whenever a filter changes. The two switches (shared
 * and private containers) are remembered in the local storage of the browser.
 */
import {blockWithSpinner, csrfToken, fetchWithCsrf} from '@lib/dom';

/** The switches remembered, with the key of their value in the local storage. */
const REMEMBERED_SWITCHES: ReadonlyArray<{id: string, key: string}> = [
  {id: 'storage-filter-shared', key: 'storage.sharedContainerFilter'},
  {id: 'storage-filter-private', key: 'storage.privateContainerFilter'}
];

/**
 * Loads the containers matching the filters.
 *
 * @param form the filter form
 * @param target the element receiving the containers
 */
async function loadContainers(form: HTMLFormElement, target: HTMLElement): Promise<void> {
  const overlay = blockWithSpinner(target);
  try {
    const response = await fetchWithCsrf(form.dataset.containersUrl ?? '', 'POST', csrfToken(form), new FormData(form));
    target.innerHTML = await response.text();
  } finally {
    overlay.remove();
  }
}

/**
 * Restores a switch from the local storage (checked when nothing is remembered), and remembers its changes.
 *
 * @param id the id of the switch
 * @param key the key of its value in the local storage
 */
function rememberSwitch(id: string, key: string): void {
  const input = document.getElementById(id);
  if (!(input instanceof HTMLInputElement)) return;
  input.checked = window.localStorage.getItem(key) !== 'false';
  input.addEventListener('change', () => window.localStorage.setItem(key, String(input.checked)));
}

const form = document.getElementById('storage-filter-form');
const containers = document.getElementById('containers');
if (form instanceof HTMLFormElement && containers !== null) {
  REMEMBERED_SWITCHES.forEach(({id, key}) => rememberSwitch(id, key));
  form.addEventListener('change', () => void loadContainers(form, containers));
  void loadContainers(form, containers);
}
