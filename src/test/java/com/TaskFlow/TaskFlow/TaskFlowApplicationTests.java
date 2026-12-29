package com.TaskFlow.TaskFlow;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** Arranca la aplicación entera: aplica las migraciones y comprueba que encajan con las entidades. */
@SpringBootTest
@ActiveProfiles("test")
@Import(EmbeddedPostgresConfig.class)
class TaskFlowApplicationTests {

	@Test
	void contextLoads() {
	}

}
