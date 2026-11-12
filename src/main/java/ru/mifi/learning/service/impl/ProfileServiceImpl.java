package ru.mifi.learning.service.impl;

import static ru.mifi.learning.service.impl.EntityFinder.findOrThrow;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.dto.ProfileRequest;
import ru.mifi.learning.dto.ProfileResponse;
import ru.mifi.learning.entity.Profile;
import ru.mifi.learning.mapper.ProfileMapper;
import ru.mifi.learning.repository.ProfileRepository;
import ru.mifi.learning.repository.UserRepository;
import ru.mifi.learning.security.AccessPolicy;
import ru.mifi.learning.service.ProfileService;

@Service
@RequiredArgsConstructor
public class ProfileServiceImpl implements ProfileService {

  private final ProfileRepository profileRepository;
  private final UserRepository userRepository;
  private final ProfileMapper profileMapper;
  private final AccessPolicy accessPolicy;

  @Override
  @Transactional(readOnly = true)
  public ProfileResponse get(Long userId) {
    accessPolicy.requireSelfOrAdmin(userId);
    return profileMapper.toResponse(findOrThrow(profileRepository, userId, "Profile"));
  }

  @Override
  @Transactional
  public ProfileResponse put(Long userId, ProfileRequest request) {
    accessPolicy.requireSelfOrAdmin(userId);
    // Пользователь без профиля (созданный в обход сервиса) получает его при первом сохранении.
    Profile profile =
        profileRepository
            .findById(userId)
            .orElseGet(
                () ->
                    profileRepository.save(
                        new Profile(findOrThrow(userRepository, userId, "User"))));
    profileMapper.update(request, profile);
    return profileMapper.toResponse(profile);
  }
}
