package fixtures.schedule;

public record RecordedMeasurement(
    java.math.BigDecimal measure
) implements java.io.Serializable {

  @Override
  public String toString() {
    return measure.toPlainString();
  }
}
