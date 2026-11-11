package ru.mifi.learning.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.learning.entity.Tag;

public interface TagRepository extends JpaRepository<Tag, Long> {

  Optional<Tag> findByName(String name);

  List<Tag> findByNameIn(Collection<String> names);
}
