package com.sinzuki.apigateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;

@SpringBootApplication
@EnableDiscoveryClient
public class ApiGatewayApplication {

	@Bean
	KeyResolver remoteAddressKeyResolver() {
		return exchange -> Mono.justOrEmpty(exchange.getRequest().getRemoteAddress())
				.map(InetSocketAddress::getHostString)
				.filter(address -> !address.isBlank())
				.switchIfEmpty(Mono.error(new IllegalStateException(
						"Cannot apply the rate limit because the request has no remote address"
				)));
	}

	public static void main(String[] args) {
		SpringApplication.run(ApiGatewayApplication.class, args);
	}
}
