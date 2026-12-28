# AUDIT_STATUS: TaskFlow API

- **Auditoría inicial:** 2026-12-25, solo lectura.
- **Última actualización:** 2026-12-27.
- **Versión descrita:** `develop` en `01db4d9`, más la persona asignada en las respuestas de tareas, de la rama `feature/task-assignee`. El 2026-12-27, `master` incluía todo lo anterior a ese cambio (pull request 25).
- **Rutas:** `controller/`, `service/`, `entity/`, etc. son relativas a `src/main/java/com/TaskFlow/TaskFlow/`.

**Cómo se verificó**

| Marca | Significado |
|---|---|
| **[P]** | Probado con JDK 21: prueba automatizada, o petición HTTP en una copia aislada con H2 en memoria |
| **[R]** | Comprobado en el PostgreSQL local con una conexión de solo lectura |
| **[G]** | Comprobado en GitHub |
| **[C]** | Leído en el código o la configuración, sin ejecutarlo |

---

## 1. Resumen ejecutivo

### Amarillo: ~85 % de completitud (estimación, no métrica; en la auditoría inicial, Rojo, ~60 %)

1. Los cinco riesgos críticos iniciales están resueltos o descartados. Los permisos, la gestión de miembros y los intentos de login y registro se controlan en el servidor.
2. Hay 65 pruebas automáticas, que el CI ejecuta en cada push y pull request. Ninguna usa base de datos.
3. Para desplegar con garantías faltan migraciones versionadas, pruebas con base de datos y configuración de producción.

---

## 2. Alcance del proyecto

**Objetivo:** API REST para gestionar proyectos y tareas en equipo, según `README.md`. El entregable no está definido en el repositorio; aquí se evalúa como **MVP desplegable**.

| Dentro de alcance (README o código) | Fuera de alcance o sin evidencia |
|---|---|
| Registro, login y JWT | Frontend (solo se conoce su origen CORS, `localhost:5173`) |
| Proyectos, miembros y transferencia de propiedad | Verificación de correo |
| Tareas con estado, prioridad y asignación | Refresh tokens |
| Auditoría de creación y modificación | Notificaciones, comentarios y adjuntos |
| Documentación OpenAPI | Infraestructura de producción |

**Stack:** Java 21, Spring Boot 3.5.16, Spring Security, Spring Data JPA, PostgreSQL, jjwt 0.12.5, springdoc 2.8.4, Lombok y Maven (`pom.xml`). Tomcat, Jackson y el driver de PostgreSQL están fijados a versiones corregidas, más nuevas que las que trae Spring Boot 3.5.16.

**Arquitectura:** monolito por capas, `controller → service → repository → entity`, con DTOs, mappers y un manejador global de excepciones. La autorización se escribe a mano en cada método de servicio.

---

## 3. Estado actual: lo que tenemos y lo que falta

No se encontraron mocks, stubs ni datos quemados en `src/main/java`.

### Permisos vigentes **[P]**

| Acción | Dueño | Miembro | Ajeno |
|---|---|---|---|
| Ver proyecto, tarea o miembros | Sí | Sí | 403 |
| Editar, eliminar o transferir el proyecto, añadir miembros | Sí | 403 | 403 |
| Expulsar a un miembro | Sí | 403 | 403 |
| Salir del proyecto | 400: debe transferirlo o eliminarlo | Sí | 404 |
| Crear, editar o eliminar tareas | Sí | 403 | 403 |
| Asignar tareas | Sí | 403 | 403 |
| Desasignar una tarea | Sí | Solo si es el asignado | 403 |
| Cambiar el estado de una tarea | Sí | Sí | 403 |

El listado de tareas de un proyecto no da error a un ajeno: le devuelve una lista vacía. No todas las combinaciones tienen una prueba permanente en el repositorio: varias se comprobaron por HTTP en la copia con H2.

### Implementado de punta a punta

- Registro y login con BCrypt y JWT; contraseñas de 8 a 72 caracteres. El mensaje y el tiempo de respuesta del login no revelan si un correo existe. **[P]**
- Límite de intentos en ventanas de 15 minutos: 5 logins fallidos por cuenta e IP, 30 por IP y 10 registros por IP. Al superarlo se responde 429 con `Retry-After`. **[P]**
- Crear, listar, editar, transferir y eliminar proyectos. El borrado elimina sus tareas. **[P]**
- Listar, añadir y expulsar miembros, y salir de un proyecto. Las tareas de quien sale quedan sin asignar. **[P]**
- Crear, leer, actualizar, asignar, desasignar y eliminar tareas. Las respuestas incluyen el ID, el nombre y el correo de la persona asignada. **[P]**
- Errores 400, 401, 403, 404, 405, 409 y 429 para los casos probados. **[P]**
- CI en cada push y pull request. **[G]**
- Configuración de ejemplo y README, seguidos en una copia limpia con H2 el 2026-12-26. **[P]**

### A medias

- **Reasignar tareas:** si la tarea ya tiene a alguien, asignarla a otra persona devuelve 403 "No tienes permiso", también al dueño (`service/TaskService.java:191`). Hay que desasignarla antes. **[P]**
- **Cuerpos que no son JSON:** `text/plain` devuelve 500 en lugar de 415. **[P]**
- **Fechas:** `dueDate` usa un formato al crear y otro al actualizar; está documentado en el README. **[P]**
- **Prioridad:** al actualizar solo se acepta en mayúsculas, y el error 400 muestra el nombre interno de la clase. **[P]**
- **Salir con la ruta antigua:** `DELETE /projects/{id}/` está obsoleta, pero sigue activa (`controller/ProjectController.java:129`). Si falta la barra final y llama el dueño, se elimina el proyecto. **[C]**
- **Swagger de `/register`:** dice que un correo en uso devuelve 400 y que la respuesta incluye un token (`controller/AuthController.java:51`, `:55`); en realidad devuelve 409 y el token es `null`. **[P]**
- **Roles:** `ADMIN` existe en `entity/Role.java`, pero ninguna regla lo usa. **[C]**

### Faltante

- Dockerfile y configuración de producción, migraciones versionadas, pruebas con base de datos, logs estructurados y health checks. **[C]**

---

## 4. Completitud por módulo

Los porcentajes son estimaciones a partir de la evidencia citada.

| Módulo | % | Estado | Evidencia | Qué falta para cerrarlo |
|---|---:|---|---|---|
| Registro y login | 95 | Parcial | `AuthServiceTest`, `AuthAttemptLimiterTest`, `AuthControllerSecurityTest` | Probar registros en PostgreSQL; compartir los contadores si hay varias instancias |
| JWT | 70 | Parcial | `security/JwtAuthenticationFilter.java:64` oculta los errores | Registrar errores, decidir sobre refresh y revocación |
| Proyectos | 90 | Parcial | `ProjectServiceTest`; consulta comprobada en **[R]** | Prueba permanente de la consulta del listado |
| Miembros | 90 | Parcial | `ProjectServiceTest`; `service/ProjectService.java:128`, `:182`, `:207` | Prueba permanente de sus consultas |
| Tareas | 90 | Parcial | `TaskServiceTest` | Unificar fechas y prioridad, reasignar en un paso, prueba permanente de la consulta del listado |
| Persistencia | 60 | Parcial | Entidades válidas contra PostgreSQL **[R]** | Migraciones, quitar `@Data` de entidades |
| Manejo de errores | 90 | Parcial | `GlobalExceptionHandlerTest` | Error 415, logger, un solo formato de error |
| Validación de entrada | 90 | Parcial | `RequestValidationTest` | Mensajes para enums inválidos |
| Roles | 20 | Parcial | `entity/Role.java` | Definir su uso o eliminar `ADMIN` |
| OpenAPI | 85 | Parcial | `security/OpenApiConfig.java` | Esquema Bearer, corregir `/register` |
| Configuración y README | 90 | Parcial | Probados en copia limpia con H2 | Probar con un PostgreSQL nuevo |
| Pruebas | 55 | Parcial | 65 sin base de datos, más `contextLoads()` | Pruebas de repositorios y de punta a punta |
| CI | 80 | Parcial | `.github/workflows/ci.yml` | Exigirlo para fusionar |
| Dependencias | 75 | Parcial | `pom.xml:8`, `:32` | Pasar a Spring Boot 4 |
| Despliegue | 5 | Faltante | Solo ejemplos en `README.md` | Dockerfile, compose y configuración de producción |

---

## 5. Riesgos

### Top 5 inicial: resultado

| Riesgo inicial | Estado | Resolución |
|---|---|---|
| 1. Control de acceso roto | Resuelto **[P]** | Los servicios comprueban al solicitante |
| 2. Cambio `username` → `name` sin migración | No afecta a la base local **[R]** | La tabla ya usa `name`. Otra base que conserve `username` sí necesitaría renombrar la columna |
| 3. Borrar proyectos con tareas daba 500 | Resuelto en bases nuevas **[P]** | `@OnDelete(CASCADE)` en `entity/Task.java:59`. La base local ya tenía esa regla **[R]**. Las bases creadas por Hibernate con una versión anterior deben recrear la clave foránea |
| 4. Configuración documentada no arrancaba | Resuelto **[P]** | `application.properties.example` y `README.md` corregidos |
| 5. Sin pruebas y errores mal clasificados | Resuelto en lo esencial **[P]** | 65 pruebas y manejadores 4xx |

**Resuelto después:** el listado de proyectos omitía los que no tienen miembros, no había CI, no se podía expulsar a nadie, quien salía conservaba sus tareas, se podían probar contraseñas sin límite, y las respuestas no indicaban a quién estaba asignada cada tarea. Los avisos de seguridad conocidos en las dependencias bajaron de 81 a 12 (base de datos OSV, 2026-12-26).

### Top 5 actual

1. **El esquema real no está en el repositorio.**
   - **Impacto:** una instalación nueva puede diferir de la base local, que tiene reglas y valores por defecto propios **[R]**.
   - **Causa:** `ddl-auto=update` y ausencia de migraciones.
   - **Acción:** adoptar Flyway y `ddl-auto=validate`. Es una dependencia nueva.
2. **Las consultas no tienen prueba permanente.**
   - **Impacto:** un fallo como el del listado de proyectos podría volver sin que el CI lo detecte.
   - **Causa:** las pruebas del repositorio simulan la base de datos.
   - **Acción:** añadir pruebas con Testcontainers. Es una dependencia nueva.
3. **Las ramas no están protegidas.**
   - **Impacto:** se puede fusionar con el CI en rojo o subir directamente a `master`.
   - **Causa:** `master` y `develop` no tienen protección, y la regla `main` está desactivada **[G]**.
   - **Acción:** exigir el CI y un pull request en ambas ramas.
4. **Quedan 12 avisos de seguridad en las dependencias.**
   - **Impacto:** no se ha comprobado cuáles afectan a esta API. El de `jjwt` trata de tokens cifrados, y aquí se usan firmados.
   - **Causa:** los más graves no tienen corrección para Spring Boot 3.5.
   - **Acción:** pasar a Spring Boot 4 cuando haya pruebas con base de datos, y retirar entonces las versiones fijadas en `pom.xml:32`.
5. **Un token robado no se puede anular.**
   - **Impacto:** sirve hasta que caduca, 240 minutos con la configuración de ejemplo.
   - **Causa:** no hay cierre de sesión ni revocación, y el filtro descarta los errores sin registrarlos (`security/JwtAuthenticationFilter.java:64`) **[C]**.
   - **Acción:** decidir si hace falta revocar tokens y registrar los errores del filtro.

### Límites conocidos del control de intentos

- Los contadores están en memoria: se borran al reiniciar y cada instancia lleva los suyos.
- No detiene ataques repartidos entre muchas IP, algo que un solo atacante con un rango IPv6 puede hacer.
- Detrás de un proxy hay que activar `server.forward-headers-strategy=native`; si no, todos los usuarios comparten el límite.
- El registro sigue revelando si un correo existe (409), aunque solo permite 10 consultas por IP cada 15 minutos.

### Quick wins

- Cambiar `printStackTrace` por un logger (`exception/GlobalExceptionHandler.java:102`).
- Responder 415 cuando el cuerpo no es JSON.
- Quitar dependencias sin uso en el código: `pom.xml:78` y `:100`.
- Eliminar cinco métodos sin llamadas: `findByNameContainingIgnoreCase`, `findByIdAndOwnerEmail`, `findAllTasksForUser`, `findByName` y `extractUserId`.
- Ignorar `src/graphify-out/` en Git.

### Deuda técnica mayor

- Autorización repetida en los servicios.
- `@Data` en entidades con relación bidireccional: `Project` ↔ `ProjectMember` provoca `StackOverflowError` en `hashCode()` **[P]**.
- Sin paginación, perfiles por entorno ni observabilidad.

---

## 6. Plan sugerido

| Orden | Paso | Condición de parada |
|---|---|---|
| 1 | Proteger `master` y `develop`, y exigir el CI | Ajuste en GitHub |
| 2 | Migraciones con Flyway y pruebas con Testcontainers | **Sí: esquema y dependencias nuevas** |
| 3 | Pasar a Spring Boot 4 | **Sí: cambio mayor de dependencias** |

> No se editará código hasta aprobar un paso y su plan de cambios.

---

## Cómo ejecutar las pruebas

```bash
./mvnw test '-Dtest=!TaskFlowApplicationTests'
```

Resultado del 2026-12-27: 65 de 65. El CI ejecuta el mismo comando sin `application.properties`. `TaskFlowApplicationTests` se ejecuta aparte con H2, porque en el repositorio se conecta a la base configurada y puede alterar su esquema.

Se necesita JDK 21. El `JAVA_HOME` de esta máquina apuntaba a JDK 17 el 2026-12-25, y con él no compila.

## Supuestos / No pude verificar

- **PostgreSQL real:** solo se consultó en modo lectura. No se probaron escrituras ni borrados. No tiene tareas asignadas, así que los datos de la persona asignada solo se comprobaron con H2.
- **Instalación nueva con PostgreSQL y Docker:** no se ejecutaron. Del compose solo se validó la sintaxis.
- **Límite de intentos detrás de un proxy real:** se probó con cabeceras `X-Forwarded-For` simuladas, no con Nginx ni con un servicio de hosting.
- **Frontend, producción y rendimiento:** no hay evidencia en el repositorio.
- **Entregable y fecha límite:** no están definidos.
