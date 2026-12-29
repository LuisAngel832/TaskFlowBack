package com.TaskFlow.TaskFlow;

import java.io.IOException;
import java.time.Duration;

import javax.sql.DataSource;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

/**
 * PostgreSQL temporal para las pruebas: arranca con ellas y se borra al terminar.
 * Como define el DataSource, las pruebas nunca se conectan a la base de application.properties.
 */
@TestConfiguration(proxyBeanMethods = false)
class EmbeddedPostgresConfig {

    @Bean(destroyMethod = "close")
    EmbeddedPostgres embeddedPostgres() throws IOException {
        return EmbeddedPostgres.builder()
                .setPGStartupWait(Duration.ofMinutes(1)) // los 10 segundos por defecto son pocos en un equipo lento
                .start();
    }

    @Bean
    DataSource dataSource(EmbeddedPostgres postgres) {
        return postgres.getPostgresDatabase();
    }
}
