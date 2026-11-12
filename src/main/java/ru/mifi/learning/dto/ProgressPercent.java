package ru.mifi.learning.dto;

/** Доля пройденных уроков в целых процентах (с округлением вниз: 100 только при всех уроках). */
public final class ProgressPercent {

  private ProgressPercent() {}

  public static int of(long completedLessons, long totalLessons) {
    if (totalLessons <= 0) {
      return 0;
    }
    return (int) Math.min(100, completedLessons * 100 / totalLessons);
  }
}
