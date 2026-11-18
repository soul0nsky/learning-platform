package ru.mifi.learning.service;

import ru.mifi.learning.dto.LessonRequest;
import ru.mifi.learning.dto.LessonResponse;
import ru.mifi.learning.dto.LessonUpdateRequest;
import ru.mifi.learning.dto.ModuleRequest;
import ru.mifi.learning.dto.ModuleResponse;
import ru.mifi.learning.dto.ModuleUpdateRequest;

/** Модули и уроки курса: правит только преподаватель курса или администратор. */
public interface CourseContentService {

  ModuleResponse addModule(Long courseId, ModuleRequest request);

  ModuleResponse updateModule(Long moduleId, ModuleUpdateRequest request);

  /** Модуль с решениями, попытками теста или прогрессом не удаляется: 409. */
  void deleteModule(Long moduleId);

  LessonResponse addLesson(Long moduleId, LessonRequest request);

  ModuleResponse getModule(Long moduleId);

  LessonResponse getLesson(Long lessonId);

  LessonResponse updateLesson(Long lessonId, LessonUpdateRequest request);

  /** Урок с решениями или прогрессом не удаляется: 409. */
  void deleteLesson(Long lessonId);
}
