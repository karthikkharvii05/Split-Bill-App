package com.smartbillapp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class SmartBillAppApplication {

	public static void main(String[] args) {
		SpringApplication.run(SmartBillAppApplication.class, args);
	}

}
