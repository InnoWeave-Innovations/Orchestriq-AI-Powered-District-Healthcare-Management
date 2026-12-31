package com.orchestriq.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
		"spring.datasource.url=jdbc:h2:mem:orchestriq_test;DB_CLOSE_DELAY=-1",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"app.jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1vcmNoZXN0cmlxLWFwcC10ZXN0LTEyMzQ1Njc4OTA=",
		"app.jwt.expiration-ms=900000"
})
class OrchestriqBackendApplicationTests {

	@Test
	void contextLoads() {
	}

}