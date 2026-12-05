package com.sinzuki.userservice.profile;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.http.MediaType.APPLICATION_JSON;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:user-profile-test;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=validate",
        "notification.lookup-token=test-lookup-token"
})
@AutoConfigureMockMvc
class UserProfileApiIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserProfileRepository repository;

    @Test
    void createsAndUpdatesOnlyTheAuthenticatedUsersProfile() throws Exception {
        mockMvc.perform(put("/api/v1/users/me")
                        .with(userJwt("keycloak-user-1", "employee-1"))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"email":"reader@example.com","displayName":"Library Reader","employeeId":"spoofed"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("keycloak-user-1"))
                .andExpect(jsonPath("$.employeeId").value("employee-1"))
                .andExpect(jsonPath("$.email").value("reader@example.com"))
                .andExpect(jsonPath("$.displayName").value("Library Reader"));

        mockMvc.perform(get("/api/v1/users/me")
                        .with(userJwt("keycloak-user-1", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("keycloak-user-1"));

        mockMvc.perform(get("/api/v1/users/me")
                        .with(userJwt("keycloak-user-2", null)))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/users/me")
                        .with(userJwt("keycloak-user-1", "employee-1"))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"email":"new-reader@example.com","displayName":"Updated Reader"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("new-reader@example.com"))
                .andExpect(jsonPath("$.displayName").value("Updated Reader"));

        assertEquals("new-reader@example.com", repository.findById("keycloak-user-1").orElseThrow().getEmail());
    }

    @Test
    void rejectsInvalidProfileInput() throws Exception {
        mockMvc.perform(put("/api/v1/users/me")
                        .with(userJwt("keycloak-user-1", null))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"email":"not-an-email","displayName":" "}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsRequestsWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectsRecipientLookupAndAppliesConsentAndEventTime() throws Exception {
        String request = """
                {"email":"consent@example.test","displayName":"Consent Reader","emailNotificationsEnabled":true}
                """;
        mockMvc.perform(put("/api/v1/users/me").with(userJwt("consent-sub", "consent-employee"))
                        .contentType(APPLICATION_JSON).content(request))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/v1/users/me").with(verifiedReader("consent-sub"))
                        .contentType(APPLICATION_JSON).content(request))
                .andExpect(status().isOk()).andExpect(jsonPath("$.emailNotificationsEnabled").value(true));
        String lookup = """
                {"employeeId":"consent-employee","occurredAt":"%s"}
                """;
        String future = lookup.formatted(Instant.now().plusSeconds(3600));
        mockMvc.perform(post(NotificationRecipientController.PATH).contentType(APPLICATION_JSON).content(future))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(NotificationRecipientController.PATH).contentType(APPLICATION_JSON)
                        .header("X-Notification-Token", "test-lookup-token")
                        .content(lookup.formatted(Instant.EPOCH)))
                .andExpect(status().isNoContent());
        mockMvc.perform(post(NotificationRecipientController.PATH).contentType(APPLICATION_JSON)
                        .header("X-Notification-Token", "test-lookup-token").content(future))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value("consent@example.test"));

        mockMvc.perform(put("/api/v1/users/me").with(verifiedReader("second-consent-sub"))
                        .contentType(APPLICATION_JSON).content(request))
                .andExpect(status().isOk());
        mockMvc.perform(post(NotificationRecipientController.PATH).contentType(APPLICATION_JSON)
                        .header("X-Notification-Token", "test-lookup-token").content(future))
                .andExpect(status().isNoContent());

        mockMvc.perform(put("/api/v1/users/me").with(verifiedReader("consent-sub"))
                        .contentType(APPLICATION_JSON)
                        .content(request.replace("consent@example.test", "updated@example.test")
                                .replace(",\"emailNotificationsEnabled\":true", "")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.emailNotificationsEnabled").value(false));
    }

    private RequestPostProcessor verifiedReader(String subject) {
        return jwt().jwt(token -> token.subject(subject)
                .claim("employeeId", "consent-employee")
                .claim("email", "consent@example.test")
                .claim("email_verified", true)).authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }

    private RequestPostProcessor userJwt(String subject, String employeeId) {
        return jwt().jwt(token -> {
            token.subject(subject);
            if (employeeId != null) {
                token.claim("employeeId", employeeId);
            }
        }).authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }
}
