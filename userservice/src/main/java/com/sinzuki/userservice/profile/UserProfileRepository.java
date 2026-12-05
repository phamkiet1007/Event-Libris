package com.sinzuki.userservice.profile;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface UserProfileRepository extends JpaRepository<UserProfile, String> {
    List<UserProfile> findTop2ByEmployeeIdAndEmailNotificationsEnabledAtLessThanEqual(
            String employeeId, Instant occurredAt);
}
