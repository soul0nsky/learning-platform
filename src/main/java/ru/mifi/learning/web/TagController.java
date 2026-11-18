package ru.mifi.learning.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ru.mifi.learning.dto.TagRequest;
import ru.mifi.learning.dto.TagResponse;
import ru.mifi.learning.service.TagService;

@Tag(name = "Теги")
@RestController
@RequestMapping("/api/tags")
@RequiredArgsConstructor
public class TagController {

  private final TagService tagService;

  @Operation(summary = "Список тегов (открыт всем)")
  @ApiResponse(responseCode = "200", description = "Теги по алфавиту")
  @GetMapping
  public List<TagResponse> list() {
    return tagService.list();
  }

  @Operation(summary = "Тег по id (открыт всем)")
  @ApiResponse(responseCode = "200", description = "Тег найден")
  @ApiResponse(responseCode = "404", description = "Тег не найден")
  @GetMapping("/{id}")
  public TagResponse get(@PathVariable Long id) {
    return tagService.get(id);
  }

  @Operation(summary = "Создать тег (преподаватель, администратор)")
  @ApiResponse(responseCode = "201", description = "Тег создан")
  @ApiResponse(responseCode = "400", description = "Пустое или слишком длинное имя")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Нужна роль TEACHER или ADMIN")
  @ApiResponse(responseCode = "409", description = "Имя занято (NAME_TAKEN)")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @PostMapping
  public ResponseEntity<TagResponse> create(@Valid @RequestBody TagRequest request) {
    TagResponse created = tagService.create(request);
    URI location =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(created.id())
            .toUri();
    return ResponseEntity.created(location).body(created);
  }

  @Operation(summary = "Удалить тег: он снимается со всех курсов (преподаватель, администратор)")
  @ApiResponse(responseCode = "204", description = "Тег удалён")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Нужна роль TEACHER или ADMIN")
  @ApiResponse(responseCode = "404", description = "Тег не найден")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(@PathVariable Long id) {
    tagService.delete(id);
    return ResponseEntity.noContent().build();
  }
}
