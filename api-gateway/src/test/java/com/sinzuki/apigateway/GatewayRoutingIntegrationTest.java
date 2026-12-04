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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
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

	@LocalServerPort
	private int gatewayPort;

	@Autowired
	private WebTestClient webTestClient;

	@MockitoBean
	private RedisRateLimiter redisRateLimiter;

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
	}

	@Test
	void routesBookApiAndPreservesPathAndRequestBody() {
		String path = "/api/v1/books/book-1";
		String body = "{\"name\":\"Gateway route test\"}";
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.APPLICATION_JSON);

		webTestClient.put()
				.uri("http://localhost:" + gatewayPort + path)
				.headers(requestHeaders -> requestHeaders.addAll(headers))
				.bodyValue(body)
				.exchange()
				.expectStatus().isOk()
				.expectBody(String.class).isEqualTo("backend-ok");
		assertEquals(path, receivedPath.get());
		assertEquals(body, receivedBody.get());
	}

	@Test
	void routesEmployeeApi() {
		String path = "/api/v1/employees/employee-1";

		webTestClient.get()
				.uri("http://localhost:" + gatewayPort + path)
				.exchange()
				.expectStatus().isOk();
		assertEquals(path, receivedPath.get());
	}

	@Test
	void routesBorrowingApi() {
		String path = "/api/v1/borrowings/borrowing-1";

		webTestClient.get()
				.uri("http://localhost:" + gatewayPort + path)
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
				.exchange()
				.expectStatus().isEqualTo(429);

		var key = org.mockito.ArgumentCaptor.forClass(String.class);
		verify(redisRateLimiter, atLeastOnce()).isAllowed(eq("books"), key.capture());
		assertFalse(key.getValue().isBlank());
	}
}
