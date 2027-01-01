package com.TaskFlow.TaskFlow.dto.request;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

class RequestValidationTest {

    private static final LocalDateTime DUE_DATE = LocalDateTime.of(2099, 1, 1, 10, 0);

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
    void taskCanBeCreatedWithTitleOnly() {
        assertEquals(0, violations(new CreateTaskRequest(1L, null, "Tarea", null, null, null)));
    }

    @Test
    void taskPriorityIsOptionalButMustBeKnown() {
        assertEquals(0, violations(createTaskWithPriority("high")));
        assertEquals(1, violations(createTaskWithPriority("URGENTE")));
        assertEquals(1, violations(createTaskWithPriority("")));
    }

    @Test
    void taskUpdateDateAcceptsASpaceOrTheFormatUsedToCreate() throws Exception {
        ObjectMapper mapper = JsonMapper.builder().findAndAddModules().build();

        assertEquals(DUE_DATE, mapper.readValue("{\"dueDate\":\"2099-01-01 10:00:00\"}", UpdateTaskRequest.class).getDueDate());
        assertEquals(DUE_DATE, mapper.readValue("{\"dueDate\":\"2099-01-01T10:00:00\"}", UpdateTaskRequest.class).getDueDate());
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
        return new CreateTaskRequest(1L, null, title, null, "HIGH", DUE_DATE);
    }

    private static CreateTaskRequest createTaskWithPriority(String priority) {
        return new CreateTaskRequest(1L, null, "Tarea", null, priority, null);
    }

    private static UpdateTaskRequest updateWithTitle(String title) {
        return new UpdateTaskRequest(title, null, null, null, null);
    }
}
