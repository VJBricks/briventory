/**
 * The script of every page: Bootstrap (its components start from their `data-bs-*` attributes), the colour mode and
 * the asynchronous cards.
 */
import 'bootstrap';
import {initAsyncCards} from '@lib/async-card';
import {initTheme} from '@lib/theme';

initTheme();
initAsyncCards();
