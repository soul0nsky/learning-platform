package ru.mifi.learning.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProgressPercentTest {

  @Test
  @DisplayName("курс без уроков даёт 0 процентов")
  void of_noLessons_returnsZero() {
    assertThat(ProgressPercent.of(0, 0)).isZero();
  }

  @Test
  @DisplayName("процент округляется вниз: 100 только когда пройдены все уроки")
  void of_partialProgress_roundsDown() {
    assertThat(ProgressPercent.of(2, 3)).isEqualTo(66);
    assertThat(ProgressPercent.of(1, 2)).isEqualTo(50);
    assertThat(ProgressPercent.of(299, 300)).isEqualTo(99);
    assertThat(ProgressPercent.of(3, 3)).isEqualTo(100);
  }
}
