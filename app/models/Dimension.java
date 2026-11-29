package models;

/**
 * The {@code Dimension} enum gives the constants that convert the dimensions of the items and of the lockers to
 * millimetres. They were the table {@code constants} of the database up to its version 0.2.0: constants of the
 * application, never stored.
 */
public enum Dimension {

  /** The width (and length) of a stud, the unit of the dimensions of the parts: 8 mm. */
  STUD(8.0),
  /** A centimetre, the unit of the dimensions of the other items: 10 mm. */
  CENTIMETRE(10.0),
  /** The height of the stud on top of a brick: 1.7 mm. */
  STUD_HEIGHT(1.7);

  // *******************************************************************************************************************
  // Attributes
  // *******************************************************************************************************************
  /** The length of this dimension, in millimetres. */
  private final double millimetres;

  // *******************************************************************************************************************
  // Construction & Initialization
  // *******************************************************************************************************************

  /**
   * Creates a dimension.
   *
   * @param millimetres its length, in millimetres.
   */
  Dimension(final double millimetres) {
    this.millimetres = millimetres;
  }

  // *******************************************************************************************************************
  // Conversions
  // *******************************************************************************************************************

  /** @return the length of this dimension, in millimetres. */
  public double getMillimetres() {
    return millimetres;
  }

  /**
   * Converts a number of this dimension to millimetres.
   *
   * @param count the number of this dimension, e.g. {@code 4} studs.
   *
   * @return the length in millimetres, e.g. {@code 32.0} for 4 studs.
   */
  public double toMillimetres(final double count) {
    return count * millimetres;
  }

}
