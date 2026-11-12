package ru.mifi.learning.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;

/** Округление до двух знаков (половина вверх) и средние для аналитики. */
final class Averages {

  private Averages() {}

  static Double round(Double value) {
    return value == null
        ? null
        : BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
  }

  /** Среднее значений; {@code null}, если значений нет. */
  static Double mean(Collection<Integer> values) {
    if (values == null || values.isEmpty()) {
      return null;
    }
    return values.stream().mapToInt(Integer::intValue).average().orElseThrow();
  }

  /** Среднее двух показателей, из которых хотя бы один задан; {@code null}, если оба пусты. */
  static Double meanOfPresent(Double first, Double second) {
    if (first == null) {
      return second;
    }
    return second == null ? first : (first + second) / 2;
  }
}
