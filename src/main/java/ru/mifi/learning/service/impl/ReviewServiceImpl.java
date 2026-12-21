package ru.mifi.learning.service.impl;

import static ru.mifi.learning.service.impl.EntityFinder.findOrThrow;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.ReviewRequest;
import ru.mifi.learning.dto.ReviewResponse;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.CourseReview;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.exception.NotFoundException;
import ru.mifi.learning.mapper.ReviewMapper;
import ru.mifi.learning.repository.CourseRepository;
import ru.mifi.learning.repository.CourseReviewRepository;
import ru.mifi.learning.repository.UserRepository;
import ru.mifi.learning.security.AccessPolicy;
import ru.mifi.learning.security.CurrentUser;
import ru.mifi.learning.service.ReviewService;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

  private final CourseReviewRepository reviewRepository;
  private final CourseRepository courseRepository;
  private final UserRepository userRepository;
  private final AccessPolicy accessPolicy;
  private final CurrentUser currentUser;
  private final ReviewMapper mapper;

  @Override
  @Transactional
  public ReviewResponse create(Long courseId, ReviewRequest request) {
    Course course = findOrThrow(courseRepository, courseId, "Course");
    accessPolicy.requireEnrolled(course);
    Long studentId = currentUser.id();
    if (reviewRepository.existsByCourseIdAndStudentId(courseId, studentId)) {
      throw new ConflictException(
          "ALREADY_REVIEWED", "Студент " + studentId + " уже оставил отзыв о курсе " + courseId);
    }
    User student = findOrThrow(userRepository, studentId, "User");
    // saveAndFlush сразу отправляет INSERT: дубль из гонки падает на ограничении в этом методе.
    CourseReview review =
        reviewRepository.saveAndFlush(
            new CourseReview(course, student, request.rating(), request.comment()));
    log.info(
        "review created id={} course={} student={} rating={}",
        review.getId(),
        courseId,
        studentId,
        review.getRating());
    return mapper.toResponse(review);
  }

  @Override
  @Transactional(readOnly = true)
  public PageResponse<ReviewResponse> reviewsOf(Long courseId, Pageable pageable) {
    if (!courseRepository.existsById(courseId)) {
      throw new NotFoundException("Course", courseId);
    }
    Page<CourseReview> page = reviewRepository.findByCourseId(courseId, pageable);
    return PageResponse.of(page.map(mapper::toResponse));
  }

  @Override
  @Transactional(readOnly = true)
  public ReviewResponse get(Long reviewId) {
    return mapper.toResponse(findOrThrow(reviewRepository, reviewId, "Review"));
  }

  @Override
  @Transactional
  public void delete(Long reviewId) {
    CourseReview review = findOrThrow(reviewRepository, reviewId, "Review");
    // getId() у прокси автора не требует его загрузки.
    accessPolicy.requireSelfOrAdmin(review.getStudent().getId());
    reviewRepository.delete(review);
    log.info("review deleted id={} course={}", reviewId, review.getCourse().getId());
  }
}
