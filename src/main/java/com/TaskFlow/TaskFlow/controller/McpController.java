package com.TaskFlow.TaskFlow.controller;

import java.io.IOException;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import com.TaskFlow.TaskFlow.mcp.TaskTools;
import com.fasterxml.jackson.annotation.JsonIncludeProperties;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.transport.HttpServletStatelessServerTransport;
import io.modelcontextprotocol.spec.McpError;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Entrada para una IA con el protocolo MCP: la biblioteca lee la petición y llama a las acciones de TaskTools. */
@Hidden
@RestController
@RequestMapping("/mcp")
public class McpController {

    private static final String INSTRUCTIONS = """
            TaskFlow organiza el trabajo en proyectos y tareas. Empieza por list_projects para conocer el projectId. \
            Antes de crear una tarea, busca con list_tasks si ya existe una parecida.""";

    private final HttpServletStatelessServerTransport transport = HttpServletStatelessServerTransport.builder()
            .jsonMapper(new JacksonMcpJsonMapper(new ObjectMapper().addMixIn(McpError.class, ErrorWithoutTrace.class)))
            .build();

    public McpController(TaskTools taskTools) {
        McpServer.sync(transport)
                .serverInfo("taskflow", "1.0")
                .instructions(INSTRUCTIONS)
                .tools(taskTools.all())
                // En el hilo de la petición: ahí están el usuario y la sesión de base de datos
                .immediateExecution(true)
                .build();
    }

    @PostMapping
    public void handle(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        transport.service(request, response);
    }

    // No hay canal que abrir ni sesión que cerrar. Sin cuerpo: el cliente solo acepta text/event-stream
    @RequestMapping(method = { RequestMethod.GET, RequestMethod.DELETE })
    public ResponseEntity<Void> notSupported() {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).header(HttpHeaders.ALLOW, "POST").build();
    }

    /** La biblioteca devuelve sus errores con la traza completa: esto deja solo el código y el mensaje. */
    @JsonIncludeProperties("jsonRpcError")
    private interface ErrorWithoutTrace {
    }
}
