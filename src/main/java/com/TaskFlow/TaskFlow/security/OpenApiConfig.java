package com.TaskFlow.TaskFlow.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI(){
        return new OpenAPI()
        .info(new Info()
        .title("API de TaskFlow")
        .version("1.0")
        .description("Documentacion de la API de taskFlow"))
        // Muestra en Swagger el botón para identificarse
        .components(new Components().addSecuritySchemes("sesion", new SecurityScheme()
        .type(SecurityScheme.Type.HTTP)
        .scheme("bearer")
        .description("Token que devuelve el login")))
        .addSecurityItem(new SecurityRequirement().addList("sesion"));
    }

}
