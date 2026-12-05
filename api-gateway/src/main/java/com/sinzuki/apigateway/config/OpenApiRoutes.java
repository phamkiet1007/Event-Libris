package com.sinzuki.apigateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

@Configuration
@ConditionalOnProperty(name = "API_DOCS_ENABLED", havingValue = "true")
public class OpenApiRoutes {
    @Bean
    RouteLocator openApiRouteLocator(
            RouteLocatorBuilder builder,
            @Value("${BOOK_SERVICE_URI:lb://bookservice}") String books,
            @Value("${EMPLOYEE_SERVICE_URI:lb://employeeservice}") String employees,
            @Value("${BORROWING_SERVICE_URI:lb://borrowingservice}") String borrowings,
            @Value("${USER_SERVICE_URI:lb://userservice}") String users
    ) {
        return builder.routes()
                .route("openapi-books", route -> route.path("/openapi/books").and().method(HttpMethod.GET)
                        .filters(filters -> filters.setPath("/v3/api-docs")).uri(books))
                .route("openapi-employees", route -> route.path("/openapi/employees").and().method(HttpMethod.GET)
                        .filters(filters -> filters.setPath("/v3/api-docs")).uri(employees))
                .route("openapi-borrowings", route -> route.path("/openapi/borrowings").and().method(HttpMethod.GET)
                        .filters(filters -> filters.setPath("/v3/api-docs")).uri(borrowings))
                .route("openapi-users", route -> route.path("/openapi/users").and().method(HttpMethod.GET)
                        .filters(filters -> filters.setPath("/v3/api-docs")).uri(users))
                .build();
    }
}
