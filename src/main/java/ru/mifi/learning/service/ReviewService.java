package ru.mifi.learning.service;

import org.springframework.data.domain.Pageable;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.ReviewRequest;
import ru.mifi.learning.dto.ReviewResponse;

public interface ReviewService {

  /** Отзыв записанного студента о курсе; второй отзыв того же студента отклоняется. */
  ReviewResponse create(Long courseId, ReviewRequest request);

  PageResponse<ReviewResponse> reviewsOf(Long courseId, Pageable pageable);

  ReviewResponse get(Long reviewId);

  /** Удаляет отзыв: автор или администратор. */
  void delete(Long reviewId);
}
