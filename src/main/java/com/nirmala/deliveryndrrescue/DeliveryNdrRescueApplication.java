package com.nirmala.deliveryndrrescue;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DeliveryNdrRescueApplication {

	public static void main(String[] args) {
		SpringApplication.run(DeliveryNdrRescueApplication.class, args);
	}

}
