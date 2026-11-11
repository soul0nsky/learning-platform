package ru.mifi.learning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.validator.constraints.URL;

/** Редко нужные данные пользователя; ключ профиля совпадает с ключом пользователя. */
@Entity
@Table(name = "profiles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Profile extends Auditable {

  @Id private Long id;

  @MapsId
  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id")
  @OnDelete(action = OnDeleteAction.CASCADE)
  @NotNull
  private User user;

  @Setter
  @Size(max = 2000)
  @Column(length = 2000)
  private String bio;

  @Setter
  @URL
  @Size(max = 500)
  @Column(name = "avatar_url", length = 500)
  private String avatarUrl;

  @Setter @Valid @Embedded private ContactInfo contacts = new ContactInfo();

  public Profile(User user) {
    this.user = user;
  }
}
