package ru.mifi.learning.seed;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.mifi.learning.dto.ContactInfoDto;
import ru.mifi.learning.dto.CreateUserRequest;
import ru.mifi.learning.dto.ProfileRequest;
import ru.mifi.learning.dto.UserResponse;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.service.ProfileService;
import ru.mifi.learning.service.UserService;

/** Шаг 1: администратор, преподаватели и студенты с профилем и контактами. */
@Component
@RequiredArgsConstructor
class DemoUsers {

  private final UserService userService;
  private final ProfileService profileService;
  private final SeedSecurity security;

  DemoAccounts create(String password) {
    // Администратор создаётся без токена: других пользователей ещё нет, а create не проверяет
    // вызывающего.
    UserResponse admin =
        userService.create(
            new CreateUserRequest("Администратор", "admin@demo.local", password, Role.ADMIN));
    UserResponse teacher =
        createAs(admin, "Иван Петров", "teacher@demo.local", password, Role.TEACHER);
    UserResponse teacher2 =
        createAs(admin, "Мария Орлова", "teacher2@demo.local", password, Role.TEACHER);
    List<UserResponse> students =
        List.of(
            createAs(admin, "Анна Смирнова", "student1@demo.local", password, Role.STUDENT),
            createAs(admin, "Борис Кузнецов", "student2@demo.local", password, Role.STUDENT),
            createAs(admin, "Виктория Попова", "student3@demo.local", password, Role.STUDENT),
            createAs(admin, "Глеб Соколов", "student4@demo.local", password, Role.STUDENT));
    fillProfiles(admin, teacher, teacher2, students);
    return new DemoAccounts(admin, teacher, teacher2, students);
  }

  private UserResponse createAs(
      UserResponse admin, String name, String email, String password, Role role) {
    return security.runAs(
        admin, () -> userService.create(new CreateUserRequest(name, email, password, role)));
  }

  private void fillProfiles(
      UserResponse admin,
      UserResponse teacher,
      UserResponse teacher2,
      List<UserResponse> students) {
    security.runAs(
        admin,
        () -> {
          profile(admin, "Администратор платформы", "+7 900 000-00-01", "@admin_demo", "Москва");
          profile(
              teacher,
              "Преподаватель Java и Hibernate",
              "+7 900 000-00-02",
              "@teacher_demo",
              "Москва");
          profile(
              teacher2, "Преподаватель баз данных", "+7 900 000-00-03", "@teacher2_demo", "Казань");
          for (int i = 0; i < students.size(); i++) {
            int number = i + 1;
            profile(
                students.get(i),
                "Студент " + number + " курса «ORM-фреймворки для Java»",
                "+7 900 100-00-0" + number,
                "@student" + number + "_demo",
                i % 2 == 0 ? "Москва" : "Санкт-Петербург");
          }
        });
  }

  private void profile(UserResponse user, String bio, String phone, String telegram, String city) {
    profileService.put(
        user.id(), new ProfileRequest(bio, null, new ContactInfoDto(phone, telegram, city)));
  }
}
