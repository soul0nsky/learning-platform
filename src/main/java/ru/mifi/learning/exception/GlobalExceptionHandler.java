package ru.mifi.learning.exception;

import static ru.mifi.learning.exception.ErrorResponses.body;
import static ru.mifi.learning.exception.ErrorResponses.lastNode;
import static ru.mifi.learning.exception.ErrorResponses.path;
import static ru.mifi.learning.exception.ErrorResponses.unauthorized;
import static ru.mifi.learning.exception.ErrorResponses.validationFailed;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.sql.SQLException;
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
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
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
    return body(ex.getStatus(), ex.getCode(), ex.getMessage(), request);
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
        request);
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
        request);
  }

  @ExceptionHandler(BadCredentialsException.class)
  public ResponseEntity<ErrorDto> handleBadCredentials(
      BadCredentialsException ex, HttpServletRequest request) {
    return body(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Неверный e-mail или пароль", request);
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
    return body(HttpStatus.FORBIDDEN, "FORBIDDEN", "Недостаточно прав для операции", request);
  }

  @ExceptionHandler(NoResourceFoundException.class)
  public ResponseEntity<ErrorDto> handleNoResource(
      NoResourceFoundException ex, HttpServletRequest request) {
    return body(HttpStatus.NOT_FOUND, "NOT_FOUND", "Ресурс не найден", request);
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<ErrorDto> handleMethodNotSupported(
      HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
    return body(
        HttpStatus.METHOD_NOT_ALLOWED,
        "METHOD_NOT_ALLOWED",
        "Метод " + ex.getMethod() + " не поддерживается для этого пути",
        request);
  }

  @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
  public ResponseEntity<ErrorDto> handleMediaTypeNotSupported(
      HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
    return body(
        HttpStatus.UNSUPPORTED_MEDIA_TYPE,
        "UNSUPPORTED_MEDIA_TYPE",
        "Тело запроса принимается только в формате application/json",
        request);
  }

  /** Клиент не принимает JSON, поэтому тело ошибки отдать нельзя: только статус 406. */
  @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
  public ResponseEntity<Void> handleMediaTypeNotAcceptable(HttpMediaTypeNotAcceptableException ex) {
    return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE).build();
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ErrorDto> handleDataIntegrity(
      DataIntegrityViolationException ex, HttpServletRequest request) {
    if (isDataException(ex)) {
      log.warn("invalid data rejected by database path={}", path(request));
      return body(
          HttpStatus.BAD_REQUEST, "INVALID_DATA", "Значение не подходит для хранения", request);
    }
    String code = ConstraintErrorCodes.codeFor(ex);
    log.warn("constraint violation rejected by database: code={} path={}", code, path(request));
    return body(
        HttpStatus.CONFLICT, code, "Операция нарушает ограничение целостности данных", request);
  }

  @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
  public ResponseEntity<ErrorDto> handleOptimisticLock(
      ObjectOptimisticLockingFailureException ex, HttpServletRequest request) {
    log.warn("optimistic lock failure path={}", path(request));
    return body(
        HttpStatus.CONFLICT,
        "STALE_VERSION",
        "Данные изменены другим пользователем, обновите и повторите",
        request);
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ErrorDto> handleUnexpected(Exception ex, HttpServletRequest request) {
    log.error("unexpected error path={}", path(request), ex);
    return body(
        HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Внутренняя ошибка сервера", request);
  }

  /** SQLSTATE класса 22 означает ошибку данных (длина, переполнение, недопустимый байт). */
  private static boolean isDataException(Throwable ex) {
    for (Throwable t = ex; t != null; t = t.getCause()) {
      if (t instanceof SQLException sql && sql.getSQLState() != null) {
        return sql.getSQLState().startsWith("22");
      }
    }
    return false;
  }
}
