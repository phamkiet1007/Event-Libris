package com.sinzuki.borrowingservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import com.sinzuki.commonservice.advice.ExceptionAdvice;

@SpringBootApplication
@Import(ExceptionAdvice.class)
public class BorrowingserviceApplication {

	public static void main(String[] args) {
		SpringApplication.run(BorrowingserviceApplication.class, args);
	}
}
