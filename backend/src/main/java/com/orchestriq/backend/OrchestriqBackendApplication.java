
package com.orchestriq.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class OrchestriqBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(
				OrchestriqBackendApplication.class,
				args
		);
	}
}
