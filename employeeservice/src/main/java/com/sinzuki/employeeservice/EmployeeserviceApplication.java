package com.sinzuki.employeeservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@AutoConfigurationPackage(basePackages = {
		"com.sinzuki.employeeservice",
		"com.sinzuki.commonservice.integration"
})
@EnableDiscoveryClient
@ComponentScan({"com.sinzuki.employeeservice", "com.sinzuki.commonservice"})
public class EmployeeserviceApplication {

	public static void main(String[] args) {
		SpringApplication.run(EmployeeserviceApplication.class, args);
	}

}
