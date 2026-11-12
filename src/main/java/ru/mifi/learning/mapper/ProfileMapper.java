package ru.mifi.learning.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import ru.mifi.learning.dto.ContactInfoDto;
import ru.mifi.learning.dto.ProfileRequest;
import ru.mifi.learning.dto.ProfileResponse;
import ru.mifi.learning.entity.ContactInfo;
import ru.mifi.learning.entity.Profile;

@Mapper(componentModel = "spring")
public interface ProfileMapper {

  @Mapping(target = "userId", source = "id")
  ProfileResponse toResponse(Profile profile);

  void update(ProfileRequest request, @MappingTarget Profile profile);

  /** Пустые колонки Hibernate грузит как {@code null}; клиенту нужен пустой объект. */
  default ContactInfoDto toContactInfoDto(ContactInfo contacts) {
    return contacts == null
        ? new ContactInfoDto(null, null, null)
        : new ContactInfoDto(contacts.getPhone(), contacts.getTelegram(), contacts.getCity());
  }

  /** У встраиваемого объекта нет публичного пустого конструктора, поэтому собираем вручную. */
  default ContactInfo toContactInfo(ContactInfoDto dto) {
    return dto == null
        ? new ContactInfo(null, null, null)
        : new ContactInfo(dto.phone(), dto.telegram(), dto.city());
  }
}
