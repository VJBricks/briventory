/**
 * The strength of a new password, estimated by zxcvbn while it is typed: the input `#password` updates the badge
 * `#passwordStrength` with the score (0 to 4), coloured red under 3, orange at 3 and green at 4.
 */
import zxcvbn from 'zxcvbn';

/** The colour classes of the badge, from score 0 to 4. */
const SCORE_CLASSES: ReadonlyArray<string> = [
  'text-bg-danger', 'text-bg-danger', 'text-bg-danger', 'text-bg-warning', 'text-bg-success'
];

const password = document.getElementById('password');
const badge = document.getElementById('passwordStrength');
if (password instanceof HTMLInputElement && badge !== null) {
  password.addEventListener('input', () => {
    const score = zxcvbn(password.value).score;
    badge.textContent = String(score);
    badge.className = `badge ${SCORE_CLASSES[score]}`;
  });
}
