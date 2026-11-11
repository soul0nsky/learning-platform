package ru.mifi.learning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import java.time.Instant;
import lombok.Getter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.proxy.HibernateProxy;

/**
 * Общий предок сущностей: временные метки и идентичность по идентификатору.
 *
 * <p>equals/hashCode заданы здесь через {@link #getId()}, чтобы их получали и сущности с {@code
 * \@MapsId}, у которых идентификатор не объявлен в {@link BaseEntity}. Эффективный класс берётся у
 * прокси без его инициализации: {@code Hibernate.getClass} вне сессии бросил бы {@code
 * LazyInitializationException}.
 */
@MappedSuperclass
public abstract class Auditable {

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  @Getter
  private Instant createdAt;

  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false)
  @Getter
  private Instant updatedAt;

  public abstract Long getId();

  @Override
  public final boolean equals(Object other) {
    if (this == other) {
      return true;
    }
    if (other == null || effectiveClass(this) != effectiveClass(other)) {
      return false;
    }
    Long id = getId();
    return id != null && id.equals(((Auditable) other).getId());
  }

  @Override
  public final int hashCode() {
    return effectiveClass(this).hashCode();
  }

  private static Class<?> effectiveClass(Object object) {
    return object instanceof HibernateProxy proxy
        ? proxy.getHibernateLazyInitializer().getPersistentClass()
        : object.getClass();
  }
}
