package ru.mifi.learning.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.BindingResult;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Переводит исключения в {@link ErrorDto}; stacktrace наружу не попадает. */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

  private final AuthenticationTrustResolver trustResolver = new AuthenticationTrustResolverImpl();

  @ExceptionHandler(ApiException.class)
  public ResponseEntity<ErrorDto> handleApi(ApiException ex, HttpServletRequest request) {
    log.debug("api exception {}: {}", ex.getCode(), ex.getMessage());
    return body(ex.getStatus(), ex.getCode(), ex.getMessage(), request, List.of());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ErrorDto> handleBodyValidation(
      MethodArgumentNotValidException ex, HttpServletRequest request) {
    BindingResult result = ex.getBindingResult();
    List<FieldErrorDto> errors =
        result.getFieldErrors().stream()
            .map(e -> new FieldErrorDto(e.getField(), e.getDefaultMessage()))
            .toList();
    return validationFailed(errors, request);
  }

  @ExceptionHandler(HandlerMethodValidationException.class)
  public ResponseEntity<ErrorDto> handleMethodValidation(
      HandlerMethodValidationException ex, HttpServletRequest request) {
    List<FieldErrorDto> errors = new ArrayList<>();
    ex.getParameterValidationResults()
        .forEach(
            result -> {
              String parameter = result.getMethodParameter().getParameterName();
              result
                  .getResolvableErrors()
                  .forEach(e -> errors.add(new FieldErrorDto(parameter, e.getDefaultMessage())));
            });
    return validationFailed(errors, request);
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ErrorDto> handleConstraintViolation(
      ConstraintViolationException ex, HttpServletRequest request) {
    List<FieldErrorDto> errors =
        ex.getConstraintViolations().stream()
            .map(v -> new FieldErrorDto(lastNode(v.getPropertyPath().toString()), v.getMessage()))
            .toList();
    return validationFailed(errors, request);
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ErrorDto> handleUnreadable(
      HttpMessageNotReadableException ex, HttpServletRequest request) {
    log.debug("unreadable request body", ex);
    return body(
        HttpStatus.BAD_REQUEST,
        "MALFORMED_REQUEST",
        "Тело запроса не удалось прочитать: проверьте JSON и допустимые значения",
        request,
        List.of());
  }

  @ExceptionHandler({
    MethodArgumentTypeMismatchException.class,
    MissingServletRequestParameterException.class
  })
  public ResponseEntity<ErrorDto> handleBadParameter(Exception ex, HttpServletRequest request) {
    String name =
        ex instanceof MethodArgumentTypeMismatchException mismatch
            ? mismatch.getName()
            : ((MissingServletRequestParameterException) ex).getParameterName();
    return body(
        HttpStatus.BAD_REQUEST,
        "BAD_PARAMETER",
        "Параметр '" + name + "' отсутствует или имеет неверный формат",
        request,
        List.of());
  }

  @ExceptionHandler(BadCredentialsException.class)
  public ResponseEntity<ErrorDto> handleBadCredentials(
      BadCredentialsException ex, HttpServletRequest request) {
    return body(
        HttpStatus.UNAUTHORIZED,
        "BAD_CREDENTIALS",
        "Неверный e-mail или пароль",
        request,
        List.of());
  }

  @ExceptionHandler(AuthenticationException.class)
  public ResponseEntity<ErrorDto> handleAuthentication(
      AuthenticationException ex, HttpServletRequest request) {
    return unauthorized(request);
  }

  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ErrorDto> handleAccessDenied(
      AccessDeniedException ex, HttpServletRequest request) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null || trustResolver.isAnonymous(authentication)) {
      return unauthorized(request);
    }
    return body(
        HttpStatus.FORBIDDEN, "FORBIDDEN", "Недостаточно прав для операции", request, List.of());
  }

  @ExceptionHandler(NoResourceFoundException.class)
  public ResponseEntity<ErrorDto> handleNoResource(
      NoResourceFoundException ex, HttpServletRequest request) {
    return body(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ресурс не найден", request, List.of());
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<ErrorDto> handleMethodNotSupported(
      HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
    return body(
        HttpStatus.METHOD_NOT_ALLOWED,
        "METHOD_NOT_ALLOWED",
        "Метод " + ex.getMethod() + " не поддерживается для этого пути",
        request,
        List.of());
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ErrorDto> handleDataIntegrity(
      DataIntegrityViolationException ex, HttpServletRequest request) {
    String code = ConstraintErrorCodes.codeFor(ex);
    log.warn("constraint violation rejected by database: code={} path={}", code, path(request));
    return body(
        HttpStatus.CONFLICT,
        code,
        "Операция нарушает ограничение целостности данных",
        request,
        List.of());
  }

  @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
  public ResponseEntity<ErrorDto> handleOptimisticLock(
      ObjectOptimisticLockingFailureException ex, HttpServletRequest request) {
    log.warn("optimistic lock failure path={}", path(request));
    return body(
        HttpStatus.CONFLICT,
        "STALE_VERSION",
        "Данные изменены другим пользователем, обновите и повторите",
        request,
        List.of());
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ErrorDto> handleUnexpected(Exception ex, HttpServletRequest request) {
    log.error("unexpected error path={}", path(request), ex);
    return body(
        HttpStatus.INTERNAL_SERVER_ERROR,
        "INTERNAL_ERROR",
        "Внутренняя ошибка сервера",
        request,
        List.of());
  }

  private ResponseEntity<ErrorDto> validationFailed(
      List<FieldErrorDto> errors, HttpServletRequest request) {
    return body(
        HttpStatus.BAD_REQUEST,
        "VALIDATION_FAILED",
        "Запрос содержит некорректные данные",
        request,
        errors);
  }

  private ResponseEntity<ErrorDto> unauthorized(HttpServletRequest request) {
    return body(
        HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Требуется аутентификация", request, List.of());
  }

  private ResponseEntity<ErrorDto> body(
      HttpStatus status,
      String code,
      String message,
      HttpServletRequest request,
      List<FieldErrorDto> fieldErrors) {
    ErrorDto dto =
        new ErrorDto(Instant.now(), status.value(), code, message, path(request), fieldErrors);
    return ResponseEntity.status(status).body(dto);
  }

  private static String path(HttpServletRequest request) {
    return request.getRequestURI();
  }

  private static String lastNode(String propertyPath) {
    return propertyPath.substring(propertyPath.lastIndexOf('.') + 1);
  }
}
