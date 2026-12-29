# AUDIT_STATUS: TaskFlow API

- **Auditoría inicial:** 2026-12-25, solo lectura.
- **Última actualización:** 2026-12-28.
- **Versión descrita:** `develop` en `4b75493`, más las migraciones y las pruebas con base de datos, de la rama `feature/database-migrations`. El 2026-12-28, `master` incluía todo lo anterior a ese cambio (pull request 27).
- **Rutas:** `controller/`, `service/`, `entity/`, etc. son relativas a `src/main/java/com/TaskFlow/TaskFlow/`.

**Cómo se verificó**

| Marca | Significado |
|---|---|
| **[P]** | Probado con JDK 21: prueba automatizada, o petición HTTP en una copia aislada con H2 en memoria o con un PostgreSQL desechable |
| **[R]** | Comprobado en el PostgreSQL local con una conexión de solo lectura |
| **[G]** | Comprobado en GitHub |
| **[C]** | Leído en el código o la configuración, sin ejecutarlo |

---

## 1. Resumen ejecutivo

### Amarillo: ~90 % de completitud (estimación, no métrica; en la auditoría inicial, Rojo, ~60 %)

1. Los cinco riesgos críticos iniciales están resueltos o descartados. Los permisos, la gestión de miembros y los intentos de login y registro se controlan en el servidor.
2. Hay 71 pruebas automáticas, 6 de ellas con un PostgreSQL real. El CI las ejecuta en cada push y pull request, y debe pasar para fusionar en `master` y `develop`.
3. Las migraciones están versionadas, pero la base local aún no las usa. Para desplegar con garantías falta la configuración de producción.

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

**Stack:** Java 21, Spring Boot 3.5.16, Spring Security, Spring Data JPA, PostgreSQL, Flyway 11.7.2, jjwt 0.12.5, springdoc 2.8.4, Lombok y Maven (`pom.xml`). Tomcat, Jackson y el driver de PostgreSQL están fijados a versiones corregidas, más nuevas que las que trae Spring Boot 3.5.16.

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
- Migraciones versionadas con Flyway, probadas en una base vacía, en una copia de la estructura local y en una creada por Hibernate. **[P]**
- CI en cada push y pull request, obligatorio para fusionar en `master` y `develop`. **[G]**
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

- Dockerfile y configuración de producción, logs estructurados y health checks. **[C]**

---

## 4. Completitud por módulo

Los porcentajes son estimaciones a partir de la evidencia citada.

| Módulo | % | Estado | Evidencia | Qué falta para cerrarlo |
|---|---:|---|---|---|
| Registro y login | 95 | Parcial | `AuthServiceTest`, `AuthAttemptLimiterTest`, `AuthControllerSecurityTest` | Compartir los contadores si hay varias instancias |
| JWT | 70 | Parcial | `security/JwtAuthenticationFilter.java:64` oculta los errores | Registrar errores, decidir sobre refresh y revocación |
| Proyectos | 95 | Parcial | `ProjectServiceTest`, `DatabaseTest` | Retirar la ruta obsoleta `DELETE /projects/{id}/` |
| Miembros | 90 | Parcial | `ProjectServiceTest`; `service/ProjectService.java:128`, `:182`, `:207` | Prueba con base de datos de la lista de miembros |
| Tareas | 90 | Parcial | `TaskServiceTest`, `DatabaseTest` | Unificar fechas y prioridad, reasignar en un paso |
| Persistencia | 85 | Parcial | `src/main/resources/db/migration`, `DatabaseTest`, `TaskFlowApplicationTests` | Pasar la base local a Flyway, quitar `@Data` de entidades |
| Manejo de errores | 90 | Parcial | `GlobalExceptionHandlerTest` | Error 415, logger, un solo formato de error |
| Validación de entrada | 90 | Parcial | `RequestValidationTest` | Mensajes para enums inválidos |
| Roles | 20 | Parcial | `entity/Role.java` | Definir su uso o eliminar `ADMIN` |
| OpenAPI | 85 | Parcial | `security/OpenApiConfig.java` | Esquema Bearer, corregir `/register` |
| Configuración y README | 90 | Parcial | Probados en copia limpia con H2 | Probar con un PostgreSQL nuevo |
| Pruebas | 75 | Parcial | 65 sin base de datos y 6 con PostgreSQL | Pruebas de punta a punta por HTTP |
| CI | 95 | Parcial | `.github/workflows/ci.yml` | Reintentar cuando falla una descarga de Maven |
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
| 5. Sin pruebas y errores mal clasificados | Resuelto en lo esencial **[P]** | 71 pruebas y manejadores 4xx |

**Resuelto después:** el listado de proyectos omitía los que no tienen miembros, no había CI, no se podía expulsar a nadie, quien salía conservaba sus tareas, se podían probar contraseñas sin límite, las respuestas no indicaban a quién estaba asignada cada tarea, el esquema no estaba en el repositorio, las consultas de los listados no tenían prueba permanente y se podía fusionar con el CI en rojo. Los avisos de seguridad conocidos en las dependencias bajaron de 81 a 12 (base de datos OSV, 2026-12-26).

### Top 5 actual

1. **La base local aún no usa Flyway.**
   - **Impacto:** la aplicación no arranca con ella: se detiene sin cambiar nada **[R]**.
   - **Causa:** sus tablas son anteriores a Flyway y no tienen historial.
   - **Acción:** copia de seguridad y un primer arranque con una opción de un solo uso. Los pasos están en `README.md`.
2. **No hay configuración de producción.**
   - **Impacto:** cada despliegue depende de pasos manuales.
   - **Causa:** el Dockerfile y el compose son solo ejemplos en `README.md`.
   - **Acción:** decidir dónde se despliega y añadirlos al repositorio.
3. **La base local usa PostgreSQL 13.22 [R].**
   - **Impacto:** no recibe correcciones de seguridad.
   - **Causa:** el soporte de la versión 13 terminó el 2025-11-13.
   - **Acción:** pasar los datos a PostgreSQL 16, que ya está instalado en el equipo.
4. **Quedan 12 avisos de seguridad en las dependencias.**
   - **Impacto:** no se ha comprobado cuáles afectan a esta API. El de `jjwt` trata de tokens cifrados, y aquí se usan firmados.
   - **Causa:** los más graves no tienen corrección para Spring Boot 3.5.
   - **Acción:** pasar a Spring Boot 4, ahora que hay pruebas con base de datos, y retirar entonces las versiones fijadas en `pom.xml:32`.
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
- Quitar dependencias sin uso en el código: `pom.xml:105` y `:127`.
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
| 1 | Pasar la base local a Flyway | **Sí: cambia el esquema de la base** |
| 2 | Pasar a Spring Boot 4 | **Sí: cambio mayor de dependencias** |
| 3 | Dockerfile y configuración de producción | Decidir antes dónde se despliega |

> No se editará código hasta aprobar un paso y su plan de cambios.

---

## Cómo ejecutar las pruebas

```bash
./mvnw test
```

Resultado del 2026-12-28: 71 de 71. No hace falta `application.properties`: las 6 que usan base de datos arrancan un PostgreSQL 16 temporal y nunca se conectan a la configurada.

Se necesita JDK 21. El `JAVA_HOME` de esta máquina apuntaba a JDK 17 el 2026-12-25, y con él no compila.

## Supuestos / No pude verificar

- **Base local:** solo se consultó en modo lectura. Las escrituras y las migraciones se probaron en copias de su estructura, con PostgreSQL 13.22 y filas de ejemplo.
- **Docker:** no se ejecutó. Del compose solo se validó la sintaxis.
- **Límite de intentos detrás de un proxy real:** se probó con cabeceras `X-Forwarded-For` simuladas, no con Nginx ni con un servicio de hosting.
- **Frontend, producción y rendimiento:** no hay evidencia en el repositorio.
- **Entregable y fecha límite:** no están definidos.
