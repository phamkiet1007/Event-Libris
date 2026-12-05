package com.sinzuki.userservice.profile;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserProfileService {
    private final UserProfileRepository repository;

    public UserProfileService(UserProfileRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public UserProfileResponse get(Jwt jwt) {
        return repository.findById(userId(jwt))
                .map(UserProfileResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User profile not found"));
    }

    @Transactional
    public UserProfileResponse save(Jwt jwt, UpdateUserProfileRequest request) {
        String userId = userId(jwt);
        String employeeId = jwt.getClaimAsString("employeeId");
        UserProfile profile = repository.findById(userId)
                .map(existing -> {
                    existing.update(request.email().trim(), request.displayName().trim(), employeeId);
                    return existing;
                })
                .orElseGet(() -> new UserProfile(
                        userId,
                        request.email().trim(),
                        request.displayName().trim(),
                        employeeId
                ));

        return UserProfileResponse.from(repository.save(profile));
    }

    private String userId(Jwt jwt) {
        String userId = jwt.getSubject();
        if (userId == null || userId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Token subject is required");
        }
        return userId;
    }
}
