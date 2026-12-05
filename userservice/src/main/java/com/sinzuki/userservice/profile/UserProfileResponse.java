package com.sinzuki.userservice.profile;

import java.time.Instant;

public record UserProfileResponse(
        String userId,
        String email,
        String displayName,
        String employeeId,
        Instant createdAt,
        Instant updatedAt,
        boolean emailNotificationsEnabled
) {
    static UserProfileResponse from(UserProfile profile) {
        return new UserProfileResponse(
                profile.getUserId(),
                profile.getEmail(),
                profile.getDisplayName(),
                profile.getEmployeeId(),
                profile.getCreatedAt(),
                profile.getUpdatedAt(),
                profile.isEmailNotificationsEnabled()
        );
    }
}
