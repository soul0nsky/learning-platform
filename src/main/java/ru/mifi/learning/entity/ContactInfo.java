package ru.mifi.learning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Контакты пользователя; колонки лежат в таблице профиля. */
@Embeddable
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ContactInfo {

  @Size(max = 32)
  @Column(length = 32)
  private String phone;

  @Size(max = 64)
  @Column(length = 64)
  private String telegram;

  @Size(max = 100)
  @Column(length = 100)
  private String city;

  public ContactInfo(String phone, String telegram, String city) {
    this.phone = phone;
    this.telegram = telegram;
    this.city = city;
  }
}
