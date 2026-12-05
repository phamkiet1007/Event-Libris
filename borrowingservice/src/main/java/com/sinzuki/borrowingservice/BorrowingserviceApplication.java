package com.sinzuki.borrowingservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import com.sinzuki.commonservice.advice.ExceptionAdvice;

@SpringBootApplication
@AutoConfigurationPackage(basePackages = {
        "com.sinzuki.borrowingservice",
        "com.sinzuki.commonservice.integration"
})
@Import(ExceptionAdvice.class)
public class BorrowingserviceApplication {

	public static void main(String[] args) {
		SpringApplication.run(BorrowingserviceApplication.class, args);
	}
}
