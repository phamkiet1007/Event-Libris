package com.sinzuki.bookservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@AutoConfigurationPackage(basePackages = {
		"com.sinzuki.bookservice",
		"com.sinzuki.commonservice.integration"
})
@EnableDiscoveryClient
@ComponentScan({"com.sinzuki.bookservice", "com.sinzuki.commonservice"})
public class BookserviceApplication {

	public static void main(String[] args) {
		SpringApplication.run(BookserviceApplication.class, args);
	}

}
