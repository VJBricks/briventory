package ch.varani.vorm.processor;

import java.util.Collection;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;

/**
 * {@code Names} converts the names of the attributes of the entities into those of the constants of the columns and
 * of the accessors, and suggests the closest name when one matches nothing.
 */
final class Names {

  /** The smallest distance a suggestion may have, for short names. */
  private static final int MINIMUM_DISTANCE = 2;

  /** The divisor of the length of a name giving the largest distance of a suggestion. */
  private static final int DISTANCE_DIVISOR = 3;

  /** No instance: the class holds functions only. */
  private Names() {
  }

  /**
   * Gives the name of the constant of an attribute, its camelCase written in upper snake_case
   * ({@code idContainerType} gives {@code ID_CONTAINER_TYPE}).
   *
   * @param attribute the name of the attribute.
   * @return the name of the constant.
   */
  static String constant(final String attribute) {
    final StringBuilder constant = new StringBuilder();
    for (int index = 0; index < attribute.length(); index++) {
      final char character = attribute.charAt(index);
      if (Character.isUpperCase(character) && index > 0) {
        constant.append('_');
      }
      constant.append(character);
    }
    return constant.toString().toUpperCase(Locale.ROOT);
  }

  /**
   * Gives a name with its first letter in upper case, as it follows {@code get}, {@code is} or {@code set}.
   *
   * @param name the name, not empty.
   * @return the name capitalised.
   */
  static String capitalize(final String name) {
    return Character.toUpperCase(name.charAt(0)) + name.substring(1);
  }

  /**
   * Gives a name starting with a lower case letter, as the name of a parameter of the type of the same name.
   *
   * @param name a name, not empty.
   * @return the name, its first letter in lower case.
   */
  static String decapitalize(final String name) {
    return Character.toLowerCase(name.charAt(0)) + name.substring(1);
  }

  /**
   * Gives the candidate closest to a name, when it is close enough to be a misspelling of it: at most a third of the
   * length of the name apart (two for short names), in edit distance.
   *
   * @param name       the name matching nothing.
   * @param candidates the names it could have been.
   * @return the closest candidate, or nothing if none is close enough.
   */
  static Optional<String> closest(final String name, final Collection<String> candidates) {
    final int largest = Math.max(MINIMUM_DISTANCE, name.length() / DISTANCE_DIVISOR);
    return candidates.stream()
                     .filter(candidate -> distance(name, candidate) <= largest)
                     .min(Comparator.comparingInt((String candidate) -> distance(name, candidate))
                                    .thenComparing(Comparator.naturalOrder()));
  }

  /**
   * Gives the edit distance between two names: the number of characters to insert, delete or replace (Levenshtein).
   *
   * @param first  a name.
   * @param second another name.
   * @return the distance.
   */
  static int distance(final String first, final String second) {
    int[] previous = new int[second.length() + 1];
    for (int column = 0; column <= second.length(); column++) {
      previous[column] = column;
    }
    for (int row = 1; row <= first.length(); row++) {
      final int[] current = new int[second.length() + 1];
      current[0] = row;
      for (int column = 1; column <= second.length(); column++) {
        final int replacement = first.charAt(row - 1) == second.charAt(column - 1) ? 0 : 1;
        current[column] = Math.min(Math.min(current[column - 1] + 1, previous[column] + 1),
                                   previous[column - 1] + replacement);
      }
      previous = current;
    }
    return previous[second.length()];
  }

}
