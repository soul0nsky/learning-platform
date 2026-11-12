package ru.mifi.learning.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import ru.mifi.learning.exception.ErrorDto;

/** Пишет {@link ErrorDto} прямо в ответ: фильтры безопасности работают до слоя контроллеров. */
@Component
@RequiredArgsConstructor
class SecurityErrorWriter {

  private final ObjectMapper objectMapper;

  void write(
      HttpServletRequest request,
      HttpServletResponse response,
      HttpStatus status,
      String code,
      String message)
      throws IOException {
    ErrorDto body =
        new ErrorDto(
            Instant.now(), status.value(), code, message, request.getRequestURI(), List.of());
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");
    objectMapper.writeValue(response.getWriter(), body);
  }
}
