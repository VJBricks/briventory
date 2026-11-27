/**
 * The part of the API of zxcvbn (4.x, CommonJS, without types of its own) used by Briventory.
 */
declare module 'zxcvbn' {
  /** The estimation of a password. */
  interface ZxcvbnResult {
    /** The score of the password, from 0 (too guessable) to 4 (very unguessable). */
    score: 0 | 1 | 2 | 3 | 4;
  }

  /**
   * Estimates the strength of a password.
   *
   * @param password the password
   * @returns its estimation
   */
  export default function zxcvbn(password: string): ZxcvbnResult;
}
