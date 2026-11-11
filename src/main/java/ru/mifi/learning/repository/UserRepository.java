package ru.mifi.learning.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.learning.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {

  Optional<User> findByEmail(String email);

  boolean existsByEmail(String email);
}
