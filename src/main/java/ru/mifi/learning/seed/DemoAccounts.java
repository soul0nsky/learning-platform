package ru.mifi.learning.seed;

import java.util.List;
import ru.mifi.learning.dto.UserResponse;

/** Созданные демо-пользователи: нужны следующим шагам, чтобы действовать от их имени. */
record DemoAccounts(
    UserResponse admin, UserResponse teacher, UserResponse teacher2, List<UserResponse> students) {

  UserResponse student(int number) {
    return students.get(number - 1);
  }
}
