package ru.mifi.learning.service;

import ru.mifi.learning.dto.ProfileRequest;
import ru.mifi.learning.dto.ProfileResponse;

public interface ProfileService {

  ProfileResponse get(Long userId);

  ProfileResponse put(Long userId, ProfileRequest request);
}
