package dk.kea.mandatorydb.neo4j.mapping;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Exact conversions for the monetary and rating properties written by Neo4jWriter. */
public final class Neo4jStorageValues {
  private Neo4jStorageValues() {}

  /** Converts two-decimal money to checked minor units without rounding. */
  public static Long minorUnits(BigDecimal amount) {
    return amount == null ? null : amount.movePointRight(2).longValueExact();
  }

  /** Restores the source decimal amount with its two fractional digits. */
  public static BigDecimal amount(Long minorUnits) {
    return minorUnits == null ? null : BigDecimal.valueOf(minorUnits, 2);
  }

  /** SQL ratings have one fractional digit; converting through decimal text avoids binary noise. */
  public static BigDecimal rating(Double score) {
    return score == null ? null : BigDecimal.valueOf(score).setScale(1, RoundingMode.UNNECESSARY);
  }
}
