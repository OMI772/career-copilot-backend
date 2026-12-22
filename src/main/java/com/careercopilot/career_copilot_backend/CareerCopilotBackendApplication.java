package com.careercopilot.career_copilot_backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point. @SpringBootApplication turns on component scanning for this
 * package and everything below it, so every @RestController, @Service and
 * @Component in com.careercopilot.career_copilot_backend.* is found and wired.
 */
@SpringBootApplication
public class CareerCopilotBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(CareerCopilotBackendApplication.class, args);
	}

}
