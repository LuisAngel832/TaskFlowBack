# AUDIT_STATUS: TaskFlow API

- **Auditoría inicial:** 2026-12-25, solo lectura.
- **Última actualización:** 2026-12-26, tras aplicar las correcciones aprobadas.
- **Versión descrita:** rama `feature/fixReadme`, commit `e5eb786` más los cambios locales **sin commit**. El repositorio remoto no contiene estas correcciones.
- **Rutas:** `controller/`, `service/`, `entity/`, etc. son relativas a `src/main/java/com/TaskFlow/TaskFlow/`.

**Cómo se verificó**

| Marca | Significado |
|---|---|
| **[P]** | Probado con JDK 21: prueba automatizada, o petición HTTP en una copia aislada con H2 en memoria |
| **[R]** | Comprobado en el PostgreSQL local con una conexión de solo lectura |
| **[C]** | Leído en el código o la configuración, sin ejecutarlo |

---

## 1. Resumen ejecutivo

### 🟡 Amarillo: ~80 % de completitud (estimación, no métrica; antes 🔴 ~60 %)

1. Los cinco riesgos críticos de la auditoría inicial están resueltos o descartados; las pruebas pasaron de 1 a 35.
2. Los permisos de proyectos y tareas se comprueban en el servidor, y los errores del cliente probados ya no devuelven 500.
3. Para desplegar con garantías faltan CI, migraciones versionadas, pruebas con base de datos y límite de intentos de login.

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

**Stack:** Java 21, Spring Boot 3.5.9, Spring Security, Spring Data JPA, PostgreSQL, jjwt 0.12.5, springdoc 2.8.4, Lombok y Maven (`pom.xml`).

**Arquitectura:** monolito por capas, `controller → service → repository → entity`, con DTOs, mappers y un manejador global de excepciones. La autorización se escribe a mano en cada método de servicio.

---

## 3. Estado actual: lo que tenemos y lo que falta

No se encontraron mocks, stubs ni datos quemados en `src/main/java`.

### Permisos vigentes **[P]**

| Acción | Dueño | Miembro | Ajeno |
|---|---|---|---|
| Ver proyecto o tarea | Sí | Sí | 403 |
| Editar o eliminar proyecto, añadir miembros | Sí | 403 | 403 |
| Crear, editar o eliminar tareas | Sí | 403 | 403 |
| Asignar tareas | Sí | 403 | 403 |
| Desasignar una tarea | Sí | Solo si es el asignado | 403 |
| Cambiar el estado de una tarea | Sí | Sí | 403 |

No todas las combinaciones tienen prueba: crear y eliminar tareas, y que un miembro edite, se revisaron en el código (`validateOwnership`, `service/TaskService.java:230`) **[C]**.

### Implementado de punta a punta

- Registro y login con BCrypt y JWT; contraseñas de 8 a 72 caracteres y mensaje único de login. **[P]**
- Crear, listar, editar y eliminar proyectos. El borrado elimina sus tareas. **[P]**
- Crear, leer, actualizar, asignar y desasignar tareas. **[P]**
- Errores 400, 401, 403, 404 y 405 para los casos probados. **[P]**
- Configuración de ejemplo y README, seguidos en una copia limpia con H2. **[P]**

### A medias

- **Expulsar miembros:** el dueño no puede expulsar a otro; `DELETE /projects/{id}/` solo elimina a quien llama (`controller/ProjectController.java:116`). **[C]**
- **Salir de un proyecto:** las tareas del miembro siguen asignadas a él. Las ve en el listado, pero recibe 403 al abrirlas. **[C]**
- **Dueños sin membresía:** al menos 7 de los 8 proyectos locales no tienen miembros **[R]**. El dueño los ve, pero no puede asignarse tareas, porque asignar exige ser miembro (`service/TaskService.java:173`) **[C]**.
- **Transferir propiedad:** acepta a alguien que no es miembro y no lo añade como tal (`service/ProjectService.java:172`). **[P]**
- **Fechas:** `dueDate` usa un formato al crear y otro al actualizar; está documentado en el README. **[P]**
- **Prioridad:** al actualizar solo se acepta en mayúsculas, y el error 400 muestra el nombre interno de la clase. **[P]**
- **Roles:** `ADMIN` existe en `entity/Role.java`, pero ninguna regla lo usa. **[C]**

### Faltante

- CI, Dockerfile, migraciones versionadas, pruebas con base de datos, rate limiting, logs estructurados y health checks. **[C]**

---

## 4. Completitud por módulo

Los porcentajes son estimaciones a partir de la evidencia citada.

| Módulo | % | Estado | Evidencia | Qué falta para cerrarlo |
|---|---:|---|---|---|
| Registro y login | 90 | Parcial | `AuthServiceTest`, `AuthControllerSecurityTest` | Límite de intentos |
| JWT | 70 | Parcial | `security/JwtAuthenticationFilter.java:64` oculta los errores | Registrar errores, decidir sobre refresh y revocación |
| Proyectos | 90 | Parcial | `ProjectServiceTest`; consulta comprobada en **[R]** | Prueba permanente de la consulta del listado |
| Miembros | 65 | Parcial | `service/ProjectService.java:123`, `:156` | Expulsar a otros, liberar tareas al salir |
| Tareas | 85 | Parcial | `TaskServiceTest` | Unificar fechas y prioridad |
| Persistencia | 60 | Parcial | Entidades válidas contra PostgreSQL **[R]** | Migraciones, quitar `@Data` de entidades |
| Manejo de errores | 85 | Parcial | `GlobalExceptionHandlerTest` | Logger, un solo formato de error |
| Validación de entrada | 90 | Parcial | `RequestValidationTest` | Mensajes para enums inválidos |
| Roles | 20 | Parcial | `entity/Role.java` | Definir su uso o eliminar `ADMIN` |
| OpenAPI | 85 | Parcial | `security/OpenApiConfig.java` | Esquema Bearer |
| Configuración y README | 90 | Parcial | Probados en copia limpia con H2 | Probar con un PostgreSQL nuevo |
| Pruebas | 50 | Parcial | 34 sin base de datos, más `contextLoads()` | Pruebas de repositorios y de punta a punta |
| Docker y CI/CD | 5 | Faltante | Solo ejemplos en `README.md`; sin workflows | Dockerfile, compose y pipeline |

---

## 5. Riesgos

### Top 5 inicial: resultado

| Riesgo inicial | Estado | Resolución |
|---|---|---|
| 1. Control de acceso roto | ✅ Resuelto **[P]** | Cinco métodos comprueban ahora al solicitante |
| 2. Cambio `username` → `name` sin migración | ✅ No afecta a la base local **[R]** | La tabla ya usa `name`. Otra base que conserve `username` sí necesitaría renombrar la columna |
| 3. Borrar proyectos con tareas daba 500 | ✅ Resuelto en bases nuevas **[P]** | `@OnDelete(CASCADE)` en `entity/Task.java:59`. La base local ya tenía esa regla **[R]**. Las bases creadas por Hibernate con una versión anterior deben recrear la clave foránea |
| 4. Configuración documentada no arrancaba | ✅ Resuelto **[P]** | `application.properties.example` y `README.md` corregidos |
| 5. Sin pruebas y errores mal clasificados | ✅ Resuelto en lo esencial **[P]** | 34 pruebas nuevas y manejadores 4xx |

También se corrigió el listado de proyectos, que omitía los que no tienen miembros: 1 entrada visible de 8 antes, 8 de 8 ahora **[R]**.

### Top 5 actual

1. **Trabajo sin guardar.**
   - **Impacto:** todas las correcciones existen solo en una carpeta local.
   - **Causa:** no se ha hecho commit; están mezcladas con cambios anteriores.
   - **Acción:** revisar y hacer commit.
2. **El esquema real no está en el repositorio.**
   - **Impacto:** una instalación nueva puede diferir de la base local, que tiene reglas y valores por defecto propios **[R]**.
   - **Causa:** `ddl-auto=update` y ausencia de migraciones.
   - **Acción:** adoptar Flyway y `ddl-auto=validate`. Es una dependencia nueva.
3. **Sin límite de intentos de login ni de registro.**
   - **Impacto:** permite probar contraseñas en masa. Aún se puede deducir si un correo existe: el registro responde 409 y el login tarda menos si no existe **[C]**.
   - **Causa:** no hay rate limiting.
   - **Acción:** limitar por IP en la API o en el proxy.
4. **Las pruebas no se ejecutan solas.**
   - **Impacto:** una regresión puede llegar a `master` sin que nadie lo note.
   - **Causa:** no hay CI, y las consultas no tienen prueba permanente.
   - **Acción:** añadir un workflow con JDK 21 y, después, Testcontainers.
5. **Ciclo de vida de los miembros incompleto.**
   - **Impacto:** no se puede expulsar a nadie, y quien sale conserva tareas asignadas.
   - **Causa:** `removeMemberFromProject` solo borra la membresía de quien llama.
   - **Acción:** añadir la expulsión por parte del dueño y desasignar al salir. Cambia la API.

### Quick wins

- Cambiar `System.out.println` (`service/AuthService.java:74`) y `printStackTrace` (`exception/GlobalExceptionHandler.java:93`) por un logger.
- Quitar dependencias sin uso en el código: `pom.xml:74` y `:96`.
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
| 1 | Revisar y hacer commit de los cambios locales | Requiere autorización |
| 2 | CI con JDK 21 que ejecute las pruebas sin base de datos | No |
| 3 | Expulsar miembros y liberar sus tareas | **Sí: cambia la API** |
| 4 | Migraciones con Flyway y pruebas con Testcontainers | **Sí: esquema y dependencias nuevas** |
| 5 | Límite de intentos de login | Puede requerir una dependencia nueva |

> No se editará código hasta aprobar un paso y su plan de cambios.

---

## Cómo ejecutar las pruebas

```bash
./mvnw test '-Dtest=!TaskFlowApplicationTests'
```

Resultado del 2026-12-26: 34 de 34, en Bash y en PowerShell, también sin `application.properties`. `TaskFlowApplicationTests` se ejecutó aparte con H2, porque en el repositorio se conecta a la base configurada y puede alterar su esquema.

Se necesita JDK 21. El `JAVA_HOME` de esta máquina apuntaba a JDK 17 el 2026-12-25, y con él no compila.

## Supuestos / No pude verificar

- **PostgreSQL real:** solo se consultó en modo lectura. No se probaron escrituras ni borrados.
- **Instalación nueva con PostgreSQL y Docker:** no se ejecutaron. Del compose solo se validó la sintaxis.
- **Eliminar tareas:** `DELETE /tasks/{id}` se revisó en el código, pero no se ejecutó.
- **Vulnerabilidades de dependencias:** no se ejecutó ningún escáner.
- **Frontend, producción y rendimiento:** no hay evidencia en el repositorio.
- **`origin/develop`:** el remoto tenía commits que no estaban en la copia local. No se auditaron.
- **Entregable y fecha límite:** no están definidos.
