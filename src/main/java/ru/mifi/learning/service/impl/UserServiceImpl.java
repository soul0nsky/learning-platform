package ru.mifi.learning.service.impl;

import static ru.mifi.learning.service.impl.EntityFinder.findOrThrow;

import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.dto.CreateUserRequest;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.RegisterRequest;
import ru.mifi.learning.dto.UpdateUserRequest;
import ru.mifi.learning.dto.UserResponse;
import ru.mifi.learning.entity.Profile;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.mapper.UserMapper;
import ru.mifi.learning.repository.CourseRepository;
import ru.mifi.learning.repository.CourseReviewRepository;
import ru.mifi.learning.repository.EnrollmentRepository;
import ru.mifi.learning.repository.ProfileRepository;
import ru.mifi.learning.repository.QuizSubmissionRepository;
import ru.mifi.learning.repository.SubmissionRepository;
import ru.mifi.learning.repository.UserRepository;
import ru.mifi.learning.security.AccessPolicy;
import ru.mifi.learning.security.CurrentUser;
import ru.mifi.learning.service.UserService;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

  private final UserRepository userRepository;
  private final ProfileRepository profileRepository;
  private final CourseRepository courseRepository;
  private final EnrollmentRepository enrollmentRepository;
  private final SubmissionRepository submissionRepository;
  private final QuizSubmissionRepository quizSubmissionRepository;
  private final CourseReviewRepository reviewRepository;
  private final PasswordEncoder passwordEncoder;
  private final UserMapper userMapper;
  private final AccessPolicy accessPolicy;
  private final CurrentUser currentUser;

  @Override
  @Transactional
  public UserResponse register(RegisterRequest request) {
    return createUser(request.name(), request.email(), request.password(), Role.STUDENT);
  }

  @Override
  @Transactional
  public UserResponse create(CreateUserRequest request) {
    return createUser(request.name(), request.email(), request.password(), request.role());
  }

  @Override
  @Transactional(readOnly = true)
  public UserResponse getCurrent() {
    return userMapper.toResponse(findOrThrow(userRepository, currentUser.id(), "User"));
  }

  @Override
  @Transactional(readOnly = true)
  public UserResponse get(Long id) {
    accessPolicy.requireSelfOrAdmin(id);
    return userMapper.toResponse(findOrThrow(userRepository, id, "User"));
  }

  @Override
  @Transactional(readOnly = true)
  public PageResponse<UserResponse> list(Role role, Pageable pageable) {
    Page<User> users =
        role == null ? userRepository.findAll(pageable) : userRepository.findByRole(role, pageable);
    return PageResponse.of(users.map(userMapper::toResponse));
  }

  @Override
  @Transactional
  public UserResponse update(Long id, UpdateUserRequest request) {
    accessPolicy.requireSelfOrAdmin(id);
    User user = findOrThrow(userRepository, id, "User");
    if (request.role() != null && request.role() != user.getRole()) {
      if (!currentUser.isAdmin()) {
        throw new AccessDeniedException("Менять роль может только администратор");
      }
      requireRoleNotInUse(user);
      user.setRole(request.role());
    }
    if (request.name() != null) {
      user.setName(request.name());
    }
    if (request.email() != null) {
      changeEmail(user, request.email());
    }
    if (request.password() != null) {
      user.setPasswordHash(passwordEncoder.encode(request.password()));
    }
    log.info("user updated id={}", id);
    return userMapper.toResponse(user);
  }

  @Override
  @Transactional
  public void delete(Long id) {
    User user = findOrThrow(userRepository, id, "User");
    if (hasLearningData(id)) {
      throw new ConflictException(
          "USER_HAS_DATA",
          "Пользователя нельзя удалить: у него есть курсы, записи, решения, попытки или отзывы");
    }
    userRepository.delete(user);
    log.info("user deleted id={}", id);
  }

  private UserResponse createUser(String name, String email, String password, Role role) {
    String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
    if (userRepository.existsByEmail(normalizedEmail)) {
      throw new ConflictException("EMAIL_TAKEN", "E-mail " + normalizedEmail + " уже занят");
    }
    User user =
        userRepository.save(
            new User(name, normalizedEmail, passwordEncoder.encode(password), role));
    // Профиль в той же транзакции: сбой на любом шаге откатывает и пользователя.
    profileRepository.save(new Profile(user));
    log.info("user created id={} role={}", user.getId(), role);
    return userMapper.toResponse(user);
  }

  private void changeEmail(User user, String email) {
    String normalized = email.trim().toLowerCase(Locale.ROOT);
    if (normalized.equals(user.getEmail())) {
      return;
    }
    if (userRepository.existsByEmail(normalized)) {
      throw new ConflictException("EMAIL_TAKEN", "E-mail " + normalized + " уже занят");
    }
    user.setEmail(normalized);
  }

  private boolean hasLearningData(Long userId) {
    return courseRepository.existsByTeacherId(userId)
        || enrollmentRepository.existsByStudentId(userId)
        || submissionRepository.existsByStudentId(userId)
        || quizSubmissionRepository.existsByStudentId(userId)
        || reviewRepository.existsByStudentId(userId);
  }

  /** Роль нельзя снять, пока на ней держатся данные: курсы преподавателя или учёба студента. */
  private void requireRoleNotInUse(User user) {
    Long id = user.getId();
    boolean inUse =
        switch (user.getRole()) {
          case TEACHER -> courseRepository.existsByTeacherId(id);
          case STUDENT ->
              enrollmentRepository.existsByStudentId(id)
                  || submissionRepository.existsByStudentId(id)
                  || quizSubmissionRepository.existsByStudentId(id)
                  || reviewRepository.existsByStudentId(id);
          default -> false;
        };
    if (inUse) {
      throw new ConflictException(
          "ROLE_IN_USE",
          "Роль " + user.getRole() + " нельзя сменить: с ней связаны курсы, учёба или отзывы");
    }
  }
}
