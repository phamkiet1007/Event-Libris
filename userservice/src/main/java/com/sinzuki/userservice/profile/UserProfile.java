package com.sinzuki.userservice.profile;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "user_profiles")
public class UserProfile {
    @Id
    @Column(name = "user_id", nullable = false, updatable = false, length = 255)
    private String userId;

    @Column(nullable = false, length = 320)
    private String email;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(name = "employee_id", length = 100)
    private String employeeId;

    @Column(name = "email_notifications_enabled_at")
    private Instant emailNotificationsEnabledAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserProfile() {
    }

    UserProfile(String userId, String email, String displayName, String employeeId) {
        this.userId = userId;
        this.email = email;
        this.displayName = displayName;
        this.employeeId = employeeId;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    void update(String email, String displayName, String employeeId) {
        if (!Objects.equals(this.email, email) || !Objects.equals(this.employeeId, employeeId)) {
            emailNotificationsEnabledAt = null;
        }
        this.email = email;
        this.displayName = displayName;
        this.employeeId = employeeId;
    }

    void setEmailNotificationsEnabled(boolean enabled) {
        if (!enabled) {
            emailNotificationsEnabledAt = null;
        } else if (emailNotificationsEnabledAt == null) {
            emailNotificationsEnabledAt = Instant.now();
        }
    }

    public boolean isEmailNotificationsEnabled() {
        return emailNotificationsEnabledAt != null;
    }

    public String getUserId() {
        return userId;
    }

    public String getEmail() {
        return email;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getEmployeeId() {
        return employeeId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
