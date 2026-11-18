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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ru.mifi.learning.dto.CategoryRequest;
import ru.mifi.learning.dto.CategoryResponse;
import ru.mifi.learning.service.CategoryService;

@Tag(name = "Категории")
@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

  private final CategoryService categoryService;

  @Operation(summary = "Список категорий (открыт всем)")
  @ApiResponse(responseCode = "200", description = "Категории по алфавиту")
  @GetMapping
  public List<CategoryResponse> list() {
    return categoryService.list();
  }

  @Operation(summary = "Категория по id (открыт всем)")
  @ApiResponse(responseCode = "200", description = "Категория найдена")
  @ApiResponse(responseCode = "404", description = "Категория не найдена")
  @GetMapping("/{id}")
  public CategoryResponse get(@PathVariable Long id) {
    return categoryService.get(id);
  }

  @Operation(summary = "Создать категорию (администратор)")
  @ApiResponse(responseCode = "201", description = "Категория создана")
  @ApiResponse(responseCode = "400", description = "Пустое или слишком длинное имя")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Нужна роль ADMIN")
  @ApiResponse(responseCode = "409", description = "Имя занято (NAME_TAKEN)")
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping
  public ResponseEntity<CategoryResponse> create(@Valid @RequestBody CategoryRequest request) {
    CategoryResponse created = categoryService.create(request);
    URI location =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(created.id())
            .toUri();
    return ResponseEntity.created(location).body(created);
  }

  @Operation(summary = "Переименовать категорию (администратор)")
  @ApiResponse(responseCode = "200", description = "Категория обновлена")
  @ApiResponse(responseCode = "400", description = "Невалидное имя")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Нужна роль ADMIN")
  @ApiResponse(responseCode = "404", description = "Категория не найдена")
  @ApiResponse(responseCode = "409", description = "Имя занято (NAME_TAKEN)")
  @PreAuthorize("hasRole('ADMIN')")
  @PatchMapping("/{id}")
  public CategoryResponse update(
      @PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
    return categoryService.update(id, request);
  }

  @Operation(summary = "Удалить категорию без курсов (администратор)")
  @ApiResponse(responseCode = "204", description = "Категория удалена")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Нужна роль ADMIN")
  @ApiResponse(responseCode = "404", description = "Категория не найдена")
  @ApiResponse(responseCode = "409", description = "В категории есть курсы (CATEGORY_IN_USE)")
  @PreAuthorize("hasRole('ADMIN')")
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(@PathVariable Long id) {
    categoryService.delete(id);
    return ResponseEntity.noContent().build();
  }
}
