package com.TaskFlow.TaskFlow.dto.request;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

class RequestValidationTest {

    private static ValidatorFactory factory;

    @BeforeAll
    static void openFactory() {
        factory = Validation.buildDefaultValidatorFactory();
    }

    @AfterAll
    static void closeFactory() {
        factory.close();
    }

    @Test
    void registrationNameAllowsUpTo50Characters() {
        assertEquals(0, violations(registerWithName("n".repeat(50))));
        assertEquals(1, violations(registerWithName("n".repeat(51))));
    }

    @Test
    void taskUpdateTitleIsOptionalButCannotBeBlank() {
        assertEquals(0, violations(updateWithTitle(null)));
        assertEquals(0, violations(updateWithTitle("Nuevo título")));
        assertEquals(1, violations(updateWithTitle("")));
        assertEquals(1, violations(updateWithTitle("   ")));
    }

    @Test
    void projectUpdateNameIsOptionalButCannotBeBlank() {
        assertEquals(0, violations(new UpdateProjectRequest(null, null)));
        assertEquals(1, violations(new UpdateProjectRequest("", null)));
        assertEquals(1, violations(new UpdateProjectRequest("   ", null)));
    }

    @Test
    void taskTitlesAllowUpTo100Characters() {
        assertEquals(0, violations(createTaskWithTitle("t".repeat(100))));
        assertEquals(1, violations(createTaskWithTitle("t".repeat(101))));
        assertEquals(0, violations(updateWithTitle("t".repeat(100))));
        assertEquals(1, violations(updateWithTitle("t".repeat(101))));
    }

    @Test
    void projectNamesAllowUpTo100Characters() {
        assertEquals(0, violations(new CreateProjectRequest("p".repeat(100), "Descripción")));
        assertEquals(1, violations(new CreateProjectRequest("p".repeat(101), "Descripción")));
        assertEquals(0, violations(new UpdateProjectRequest("p".repeat(100), null)));
        assertEquals(1, violations(new UpdateProjectRequest("p".repeat(101), null)));
    }

    private static int violations(Object request) {
        return factory.getValidator().validate(request).size();
    }

    private static RegisterRequest registerWithName(String name) {
        return new RegisterRequest(name, "user@example.com", "password123");
    }

    private static CreateTaskRequest createTaskWithTitle(String title) {
        return new CreateTaskRequest(1L, null, title, null, "HIGH", LocalDateTime.of(2099, 1, 1, 10, 0));
    }

    private static UpdateTaskRequest updateWithTitle(String title) {
        return new UpdateTaskRequest(title, null, null, null, null);
    }
}
