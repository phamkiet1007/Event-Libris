package com.sinzuki.apigateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.cloud.gateway.filter.ratelimit.RateLimiter;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"eureka.client.enabled=false"
})
class GatewayRoutingIntegrationTest {

	private static final HttpServer backend = createBackend();
	private static final AtomicReference<String> receivedPath = new AtomicReference<>();
	private static final AtomicReference<String> receivedBody = new AtomicReference<>();
	private static final AtomicReference<String> receivedAuthorization = new AtomicReference<>();

	@LocalServerPort
	private int gatewayPort;

	@Autowired
	private WebTestClient webTestClient;

	@MockitoBean
	private RedisRateLimiter redisRateLimiter;

	@MockitoBean
	private ReactiveJwtDecoder jwtDecoder;

	@BeforeEach
	void allowRequestsByDefault() {
		when(redisRateLimiter.isAllowed(anyString(), anyString()))
				.thenReturn(Mono.just(new RateLimiter.Response(true, Map.of())));
	}

	private static HttpServer createBackend() {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
			server.createContext("/", exchange -> {
			receivedPath.set(exchange.getRequestURI().toString());
			receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			receivedAuthorization.set(exchange.getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION));
			byte[] response = "backend-ok".getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("Content-Type", "text/plain");
			exchange.sendResponseHeaders(200, response.length);
			try (var output = exchange.getResponseBody()) {
				output.write(response);
			}
			});
			server.start();
			return server;
		} catch (IOException e) {
			throw new ExceptionInInitializerError(e);
		}
	}

	@AfterAll
	static void stopBackend() {
		backend.stop(0);
	}

	@DynamicPropertySource
	static void gatewayRoutes(DynamicPropertyRegistry registry) {
		String uri = "http://localhost:" + backend.getAddress().getPort();
		registry.add("BOOK_SERVICE_URI", () -> uri);
		registry.add("EMPLOYEE_SERVICE_URI", () -> uri);
		registry.add("BORROWING_SERVICE_URI", () -> uri);
		registry.add("USER_SERVICE_URI", () -> uri);
	}

	@Test
	void routesBookApiAndPreservesPathAndRequestBody() {
		String path = "/api/v1/books/book-1";
		String body = "{\"name\":\"Gateway route test\"}";
		String token = tokenFor("ADMIN");
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.APPLICATION_JSON);
		headers.setBearerAuth(token);

		webTestClient.put()
				.uri("http://localhost:" + gatewayPort + path)
				.headers(requestHeaders -> requestHeaders.addAll(headers))
				.bodyValue(body)
				.exchange()
				.expectStatus().isOk()
				.expectBody(String.class).isEqualTo("backend-ok");
		assertEquals(path, receivedPath.get());
		assertEquals(body, receivedBody.get());
		assertEquals("Bearer " + token, receivedAuthorization.get());
	}

	@Test
	void routesEmployeeApi() {
		String path = "/api/v1/employees/employee-1";

		webTestClient.get()
				.uri("http://localhost:" + gatewayPort + path)
				.headers(headers -> headers.setBearerAuth(tokenFor("ADMIN")))
				.exchange()
				.expectStatus().isOk();
		assertEquals(path, receivedPath.get());
	}

	@Test
	void routesBorrowingApi() {
		String path = "/api/v1/borrowings/borrowing-1";

		webTestClient.get()
				.uri("http://localhost:" + gatewayPort + path)
				.headers(headers -> headers.setBearerAuth(tokenFor("USER")))
				.exchange()
				.expectStatus().isOk();
		assertEquals(path, receivedPath.get());
	}

	@Test
	void routesNotificationApi() {
		String path = "/api/v1/notifications";

		webTestClient.get()
				.uri("http://localhost:" + gatewayPort + path)
				.headers(headers -> headers.setBearerAuth(tokenFor("USER")))
				.exchange()
				.expectStatus().isOk();
		assertEquals(path, receivedPath.get());
	}

	@Test
	void routesCurrentUserProfileApi() {
		String path = "/api/v1/users/me";

		webTestClient.get()
				.uri("http://localhost:" + gatewayPort + path)
				.headers(headers -> headers.setBearerAuth(tokenFor("USER")))
				.exchange()
				.expectStatus().isOk();
		assertEquals(path, receivedPath.get());
	}

	@Test
	void rateLimitedRequestIsRejectedWithTooManyRequests() {
		when(redisRateLimiter.isAllowed(eq("books"), anyString()))
				.thenReturn(Mono.just(new RateLimiter.Response(false, Map.of())));

		webTestClient.get()
				.uri("http://localhost:" + gatewayPort + "/api/v1/books")
				.headers(headers -> headers.setBearerAuth(tokenFor("USER")))
				.exchange()
				.expectStatus().isEqualTo(429);

		var key = org.mockito.ArgumentCaptor.forClass(String.class);
		verify(redisRateLimiter, atLeastOnce()).isAllowed(eq("books"), key.capture());
		assertFalse(key.getValue().isBlank());
	}

	@Test
	void unauthenticatedRequestIsUnauthorized() {
		webTestClient.get()
				.uri("http://localhost:" + gatewayPort + "/api/v1/books")
				.exchange()
				.expectStatus().isUnauthorized();
	}

	@Test
	void userCannotAccessEmployeeApi() {
		webTestClient.get()
				.uri("http://localhost:" + gatewayPort + "/api/v1/employees")
				.headers(headers -> headers.setBearerAuth(tokenFor("USER")))
				.exchange()
				.expectStatus().isForbidden();
	}

	@Test
	void userCannotWriteBookApi() {
		webTestClient.post()
				.uri("http://localhost:" + gatewayPort + "/api/v1/books")
				.headers(headers -> headers.setBearerAuth(tokenFor("USER")))
				.contentType(MediaType.APPLICATION_JSON)
				.bodyValue("{}")
				.exchange()
				.expectStatus().isForbidden();
	}

	private String tokenFor(String role) {
		String token = "test-token-" + role;
		Instant now = Instant.now();
		Jwt jwt = Jwt.withTokenValue(token)
				.header("alg", "RS256")
				.issuer("http://localhost:8081/realms/event-libris")
				.subject("test-user")
				.audience(List.of("event-libris-api"))
				.issuedAt(now)
				.expiresAt(now.plusSeconds(300))
				.claim("realm_access", Map.of("roles", List.of(role)))
				.build();
		when(jwtDecoder.decode(token)).thenReturn(Mono.just(jwt));
		return token;
	}
}
