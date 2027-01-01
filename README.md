<p align="center">
  <img src="https://img.shields.io/badge/Spring%20Boot-3.5.16-brightgreen?style=for-the-badge&logo=spring-boot" alt="Spring Boot"/>
  <img src="https://img.shields.io/badge/Java-21-orange?style=for-the-badge&logo=openjdk" alt="Java"/>
  <img src="https://img.shields.io/badge/PostgreSQL-Database-blue?style=for-the-badge&logo=postgresql" alt="PostgreSQL"/>
  <img src="https://img.shields.io/badge/JWT-Authentication-red?style=for-the-badge&logo=json-web-tokens" alt="JWT"/>
</p>

<h1 align="center">TaskFlow API</h1>

<p align="center">
  <strong>Una API RESTful moderna para gestión de proyectos y tareas colaborativas</strong>
</p>

<p align="center">
  <a href="#características">Características</a> •
  <a href="#tecnologías">Tecnologías</a> •
  <a href="#inicio-rápido">Inicio Rápido</a> •
  <a href="#endpoints">Endpoints</a> •
  <a href="#conectar-una-ia">Conectar una IA</a> •
  <a href="#respuestas-de-la-api">Respuestas</a> •
  <a href="#contribuir">Contribuir</a>
</p>

---

## Descripción

**TaskFlow** es una API REST robusta diseñada para la gestión eficiente de proyectos y tareas en equipos de trabajo. Permite a los usuarios crear proyectos, asignar tareas, gestionar miembros del equipo y realizar seguimiento del progreso de las actividades.

## Características

- **Autenticación segura** con JWT (JSON Web Tokens)
- **Permisos por proyecto** para propietario y miembros
- **Gestión de proyectos** con transferencia de propiedad
- **Gestión de tareas** con estados y prioridades
- **Conexión con una IA** (MCP) que crea, edita, asigna y sigue tareas
- **Colaboración en equipo** - agregar, listar y expulsar miembros
- **Auditoría automática** de creación y modificación
- **Documentación OpenAPI/Swagger** integrada
- **Validación de datos** robusta

## Tecnologías

| Tecnología | Versión | Descripción |
|------------|---------|-------------|
| **Java** | 21 | Lenguaje de programación |
| **Spring Boot** | 3.5.16 | Framework principal |
| **Spring Security** | 6.x | Seguridad y autenticación |
| **Spring Data JPA** | 3.x | Persistencia de datos |
| **PostgreSQL** | Latest | Base de datos relacional |
| **Flyway** | 11.x | Migraciones de la base de datos |
| **JWT (jjwt)** | 0.12.5 | Tokens de autenticación |
| **MCP Java SDK** | 2.2.1 | Conexión con una IA |
| **Lombok** | Latest | Reducción de boilerplate |
| **SpringDoc OpenAPI** | Latest | Documentación de API |
| **Maven** | 3.x | Gestión de dependencias |

## Inicio Rápido

### Prerrequisitos

- Java 21 o superior
- PostgreSQL 13+
- Maven no es necesario: el repositorio incluye Maven Wrapper (`mvnw`)

### Instalación

1. **Clonar el repositorio**
   ```bash
   git clone https://github.com/LuisAngel832/TaskFlowBack.git
   cd TaskFlowBack
   ```

2. **Configurar la base de datos**
   
   Crea una base de datos PostgreSQL:
   ```sql
   CREATE DATABASE taskflow_db;
   ```

   Déjala vacía: la aplicación crea las tablas la primera vez que arranca. Si ya tenías una base con tablas, sigue [estos pasos](#si-tu-base-es-anterior-a-flyway).

3. **Configurar la aplicación**
   
   Copia el archivo de ejemplo. Si ya tienes un `application.properties`, este comando lo sobrescribe:
   ```bash
   cp application.properties.example src/main/resources/application.properties
   ```
   
   Define las variables de entorno en la misma terminal en la que ejecutarás la aplicación.
   
   Linux, macOS o Git Bash:
   ```bash
   export DB_PASSWORD='tu_contraseña'
   export JWT_SECRET="$(openssl rand -base64 32)"
   ```
   
   PowerShell:
   ```powershell
   $env:DB_PASSWORD = 'tu_contraseña'
   $bytes = New-Object byte[] 32
   [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
   $env:JWT_SECRET = [Convert]::ToBase64String($bytes)
   ```
   
   | Variable | Obligatoria | Valor por defecto |
   |----------|-------------|-------------------|
   | `DB_PASSWORD` | Sí | - |
   | `JWT_SECRET` | Sí, en Base64 y de 32 bytes o más | - |
   | `DB_URL` | No | `jdbc:postgresql://localhost:5432/taskflow_db` |
   | `DB_USERNAME` | No | `postgres` |
   | `CORS_ALLOWED_ORIGINS` | No | `http://localhost:5173` |
   
   Guarda el valor de `JWT_SECRET` y reutilízalo: si cambia, los tokens emitidos dejan de ser válidos.
   
   Los límites de intentos se cambian en `application.properties`:
   
   | Propiedad | Valor por defecto | Qué limita |
   |-----------|-------------------|------------|
   | `taskflow.security.attempts.login-per-account` | 5 | Logins fallidos en una cuenta desde la misma IP |
   | `taskflow.security.attempts.login-per-ip` | 30 | Logins fallidos desde una IP, sumando todas las cuentas |
   | `taskflow.security.attempts.register-per-ip` | 10 | Registros desde una IP, incluidos los rechazados porque el correo ya existe |
   | `taskflow.security.attempts.window-min` | 15 | Minutos que dura cada límite |
   
   Los contadores están en memoria: se borran al reiniciar y, con varias instancias, cada una lleva los suyos.
   
   > **Si la API está detrás de un proxy** (Nginx, Render, Railway...), añade `server.forward-headers-strategy=native`. Sin esa línea, todos los usuarios comparten la IP del proxy y los fallos de unos bloquean a los demás. Tomcat solo acepta la cabecera `X-Forwarded-For` si el proxy se conecta desde una IP privada; en otro caso, configura también `server.tomcat.remoteip.internal-proxies`.

4. **Ejecutar la aplicación**
   
   En Linux o macOS (`chmod` solo hace falta la primera vez):
   ```bash
   chmod +x mvnw
   ./mvnw spring-boot:run
   ```
   
   O en Windows (PowerShell):
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

5. **Acceder a la documentación**
   
   Una vez iniciada la aplicación, accede a:
   - Swagger UI: `http://localhost:8080/swagger-ui/index.html`
   - OpenAPI JSON: `http://localhost:8080/v3/api-docs`

## Endpoints

### Autenticación (`/api/v1/auth`)

| Método | Endpoint | Descripción |
|--------|----------|-------------|
| `POST` | `/register` | Registrar nuevo usuario |
| `POST` | `/login` | Iniciar sesión |
| `GET` | `/me` | Obtener usuario actual (requiere token) |

> `/login` y `/register` responden `429` al superar el límite de intentos: por defecto, 5 logins fallidos por cuenta, 30 por IP y 10 registros por IP cada 15 minutos. El campo `message` indica cuántos minutos hay que esperar, y la cabecera `Retry-After`, los segundos.

### Proyectos (`/api/v1/projects`)

| Método | Endpoint | Descripción |
|--------|----------|-------------|
| `POST` | `/` | Crear proyecto |
| `GET` | `/all` | Obtener mis proyectos |
| `GET` | `/{projectId}` | Obtener proyecto por ID (propietario o miembros) |
| `PUT` | `/{projectId}` | Actualizar proyecto (solo propietario) |
| `DELETE` | `/{projectId}` | Eliminar proyecto y todas sus tareas (solo propietario) |
| `POST` | `/{projectId}?userEmail={email}` | Agregar miembro (solo propietario) |
| `GET` | `/{projectId}/members` | Listar propietario y miembros (propietario o miembros) |
| `DELETE` | `/{projectId}/members/{userId}` | Expulsar a un miembro (solo propietario) o salir del proyecto (con tu propio ID) |
| `DELETE` | `/{projectId}/` | Obsoleto: salir del proyecto. Usa la ruta anterior |
| `PUT` | `/transfer-project` | Transferir propiedad a un miembro (solo propietario) |

> Cuando alguien sale o es expulsado, sus tareas del proyecto quedan sin asignar. El propietario no puede salir: debe transferir el proyecto, y entonces sigue como miembro, o eliminarlo.

> No uses `DELETE /{projectId}/` en código nuevo: si falta la barra final y quien llama es el propietario, se elimina el proyecto con todas sus tareas.

> Si Hibernate creó tu base con una versión anterior, eliminar un proyecto con tareas sigue devolviendo un error 500: hay que recrear la clave foránea de `tasks.project_id` con `ON DELETE CASCADE`.

### Tareas (`/api/v1/tasks`)

| Método | Endpoint | Descripción |
|--------|----------|-------------|
| `POST` | `/` | Crear tarea (solo propietario) |
| `GET` | `/project/{projectId}` | Obtener las tareas de un proyecto |
| `GET` | `/{projectId}/{taskId}` | Obtener tarea por ID (propietario o miembros) |
| `PUT` | `/{taskId}` | Actualizar tarea (solo propietario) |
| `DELETE` | `/{taskId}` | Eliminar tarea (solo propietario) |
| `PATCH` | `/status/{taskId}` | Cambiar estado (propietario o miembros) |
| `PUT` | `/{taskId}/assign/{userId}` | Asignar tarea a un miembro o al propietario; si ya tenía a otra persona, la sustituye (solo propietario) |
| `PUT` | `/{taskId}/unassign/{userId}` | Desasignar tarea (propietario o usuario asignado) |

> Para crear una tarea bastan `projectId` y `title`: sin `priority` queda en `MEDIUM`, y `dueDate` es opcional. Una fecha se puede cambiar, pero no quitar.

> El formato de `dueDate` es `2026-02-01T10:00:00`. Al actualizar también se acepta `2026-02-01 10:00:00`.

### Tokens personales (`/api/v1/tokens`)

| Método | Endpoint | Descripción |
|--------|----------|-------------|
| `POST` | `/` | Crear un token con `name` y, si quieres, `expiresInDays` (90 por defecto, 365 como máximo) |
| `GET` | `/` | Listar mis tokens, sin su valor |
| `DELETE` | `/{tokenId}` | Revocar un token, que deja de valer de inmediato |

> Un token personal solo vale en `/mcp`. Sirve para [conectar una IA](#conectar-una-ia), no para usar el resto de la API.

## Respuestas de la API

### Usuario
`token` solo tiene valor en la respuesta de `/login`; en `/register` y `/me` es `null`.
```json
{
  "id": 1,
  "username": "john",
  "email": "john@example.com",
  "token": "<tu_token_jwt>"
}
```

### Proyecto
```json
{
  "id": 1,
  "projectName": "Mi Proyecto",
  "description": "Descripción del proyecto",
  "ownerEmail": "john@example.com"
}
```

### Miembro
`joinedAt` es `null` si el propietario no tiene registro de miembro.
```json
{
  "userId": 5,
  "name": "john",
  "email": "john@example.com",
  "joinedAt": "2026-02-01T10:00:00"
}
```

### Tarea
`assigneeId`, `assigneeName` y `assigneeEmail` son `null` si la tarea no tiene a nadie asignado, y `dueDate`, si no tiene fecha.
```json
{
  "id": 1,
  "taskName": "Implementar feature",
  "description": "Descripción de la tarea",
  "status": "TO_DO",
  "priority": "HIGH",
  "dueDate": "2026-02-01T10:00",
  "projectId": 1,
  "assigneeId": 5,
  "assigneeName": "john",
  "assigneeEmail": "john@example.com"
}
```

### Token personal
`token` solo aparece al crearlo; después no se puede volver a ver. `lastUsedAt` es `null` si no se ha usado.
```json
{
  "id": 1,
  "name": "Claude en mi portátil",
  "token": "tfk_...",
  "createdAt": "2026-02-01T10:00:00",
  "expiresAt": "2026-05-02T10:00:00",
  "lastUsedAt": null
}
```

### Estados de Tarea
| Estado | Descripción |
|--------|-------------|
| `TO_DO` | Pendiente |
| `IN_PROGRESS` | En progreso |
| `DONE` | Completada |

### Prioridades de Tarea
| Prioridad | Descripción |
|-----------|-------------|
| `LOW` | Baja |
| `MEDIUM` | Media |
| `HIGH` | Alta |

## Autenticación

La API utiliza **JWT (JSON Web Tokens)** para la autenticación. Para acceder a los endpoints protegidos:

1. **Registrarse e iniciar sesión**: el token se obtiene en `/login` y dura 240 minutos
2. **Incluir el token** en el header de las peticiones:
   ```
   Authorization: Bearer <tu_token_jwt>
   ```

### Ejemplo de uso con cURL (Bash o Git Bash)

```bash
# Registrar usuario
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"name":"john","email":"john@example.com","password":"password123"}'

# Login
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"john@example.com","password":"password123"}'

# Crear proyecto (con token)
curl -X POST http://localhost:8080/api/v1/projects \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <tu_token>" \
  -d '{"projectName":"Mi Proyecto","description":"Mi primer proyecto"}'
```

## Conectar una IA

Una IA compatible con [MCP](https://modelcontextprotocol.io) puede trabajar con tus tareas en `http://localhost:8080/mcp`, con tus mismos permisos.

1. **Crea un token personal** con el token que devuelve el login. Copia el campo `token` de la respuesta, porque no se vuelve a mostrar:
   ```bash
   curl -X POST http://localhost:8080/api/v1/tokens \
     -H "Content-Type: application/json" \
     -H "Authorization: Bearer <tu_token_jwt>" \
     -d '{"name":"Claude"}'
   ```
   También puedes hacerlo en Swagger: pulsa **Authorize**, pega el token del login y usa `POST /api/v1/tokens`.

2. **Añade TaskFlow a tu IA.** En Claude Code:
   ```bash
   claude mcp add --transport http taskflow http://localhost:8080/mcp --header "Authorization: Bearer <tu_token_personal>"
   ```
   Vale solo en la carpeta en la que ejecutas el comando; con `--scope user`, en todas. En otras IA, los datos son los mismos: servidor HTTP, esa dirección y la cabecera `Authorization`.

3. **Pídele algo,** por ejemplo: "Crea en TaskFlow una tarea para revisar el README" o "¿Cómo va el proyecto?".

| Acción | Qué hace | Quién puede |
|--------|----------|-------------|
| `list_projects` | Ver los proyectos | El usuario del token |
| `list_members` | Ver a las personas de un proyecto, con su correo | Propietario o miembros |
| `list_tasks` | Ver las tareas en forma breve, con filtros y páginas | Propietario o miembros |
| `get_task` | Ver una tarea completa | Propietario o miembros |
| `project_progress` | Contar las tareas por estado, las vencidas y las que no tienen a nadie | Propietario o miembros |
| `create_task` | Crear una tarea y, si se quiere, asignarla | Solo propietario |
| `update_task` | Editar el título, la descripción, la prioridad o la fecha | Solo propietario |
| `change_task_status` | Cambiar el estado | Propietario o miembros |
| `assign_task` | Asignar una tarea o pasarla a otra persona | Solo propietario |

La IA no puede eliminar tareas ni proyectos, añadir o expulsar miembros, ni dejar una tarea sin asignar.

Al editar una tarea o pasarla a otra persona, el dato anterior no se guarda. Las tareas que crea quedan registradas a tu nombre.

Lo que consulta, incluidos el nombre y el correo de los miembros, llega al proveedor de la IA que uses.

> Quien tenga tu token personal actúa como tú en `/mcp` hasta que caduque o lo revoques. No lo subas al repositorio.

> La IA tiene que ejecutarse donde pueda llegar a esa dirección: con `localhost`, en tu mismo equipo. Las que se conectan desde internet, como claude.ai o ChatGPT, todavía no pueden usarla.

## Arquitectura del Proyecto

```
src/main/java/com/TaskFlow/TaskFlow/
├── TaskFlowApplication.java      # Clase principal
├── controller/                   # Controladores REST y entrada para la IA
│   ├── ApiTokenController.java
│   ├── AuthController.java
│   ├── McpController.java
│   ├── ProjectController.java
│   └── TaskController.java
├── dto/                          # Data Transfer Objects
│   ├── request/                     # DTOs de entrada
│   └── response/                    # DTOs de salida
├── entity/                       # Entidades JPA
│   ├── User.java
│   ├── Project.java
│   ├── Task.java
│   └── ...
├── exception/                    # Manejo de excepciones
│   ├── GlobalExceptionHandler.java
│   └── ...
├── mapper/                       # Mappers Entity <-> DTO
├── mcp/                          # Acciones que puede usar una IA
├── repository/                   # Repositorios JPA
├── security/                     # Configuración de seguridad
│   ├── SecurityConfig.java
│   ├── JwtService.java
│   └── ...
└── service/                      # Lógica de negocio
    ├── ApiTokenService.java
    ├── AuthService.java
    ├── ProjectService.java
    └── TaskService.java
```

## Cambios en la base de datos

[Flyway](https://documentation.red-gate.com/flyway) crea y cambia las tablas con los archivos SQL de `src/main/resources/db/migration`. Al arrancar, la aplicación aplica en orden los que falten. Después, Hibernate comprueba que las tablas encajan con las entidades; si no encajan, la aplicación no arranca.

Para cambiar una tabla:

1. Añade el archivo siguiente, por ejemplo `V5__horas_estimadas.sql`.
2. Cambia la entidad en el mismo commit.
3. Ejecuta `./mvnw test`, que aplica todas las migraciones en una base temporal.

> No edites ni borres una migración que ya se haya aplicado en alguna base. Si la editas, Flyway lo detecta y la aplicación no arranca.

### Si tu base es anterior a Flyway

La aplicación no arranca con una base que ya tiene tablas pero no el historial de Flyway. Sigue estos pasos una sola vez:

1. Haz una copia de seguridad, con el nombre de tu base:
   ```bash
   pg_dump -h localhost -U postgres -F c -f taskflow.dump taskflow_db
   ```

2. En tu `application.properties`, cambia `spring.jpa.hibernate.ddl-auto` a `validate`.

3. Arranca con esta variable, que da por aplicada la migración `V1` y ejecuta las siguientes.

   Linux, macOS o Git Bash:
   ```bash
   SPRING_FLYWAY_BASELINEONMIGRATE=true ./mvnw spring-boot:run
   ```

   PowerShell:
   ```powershell
   $env:SPRING_FLYWAY_BASELINEONMIGRATE = 'true'
   .\mvnw.cmd spring-boot:run
   ```

4. Cierra esa terminal. Los siguientes arranques ya no necesitan la variable.

## Testing

Ejecutar las pruebas:

```bash
./mvnw test
```

No necesitan configuración: las que usan base de datos arrancan un PostgreSQL temporal y nunca se conectan a la de tu `application.properties`. La primera vez se descargan unos 120 MB.

## Docker (Opcional)

El repositorio no incluye estos archivos: son un punto de partida para crearlos en la raíz. Antes de construir la imagen, completa el paso 3 de la instalación y genera el JAR con `./mvnw package -DskipTests`.

```dockerfile
# Dockerfile
FROM eclipse-temurin:21-jdk-alpine
WORKDIR /app
COPY target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```

```yaml
# docker-compose.yml
services:
  app:
    build: .
    ports:
      - "8080:8080"
    environment:
      - DB_URL=jdbc:postgresql://db:5432/taskflow_db
      - DB_USERNAME=taskflow
      - DB_PASSWORD=${DB_PASSWORD}
      - JWT_SECRET=${JWT_SECRET}
    depends_on:
      db:
        condition: service_healthy

  db:
    image: postgres:15-alpine
    environment:
      - POSTGRES_DB=taskflow_db
      - POSTGRES_USER=taskflow
      - POSTGRES_PASSWORD=${DB_PASSWORD}
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U taskflow -d taskflow_db"]
      interval: 5s
      timeout: 3s
      retries: 10
    volumes:
      - postgres_data:/var/lib/postgresql/data

volumes:
  postgres_data:
```

## Contribuir

1. Fork el proyecto
2. Crea tu rama de feature (`git checkout -b feature/AmazingFeature`)
3. Commit tus cambios (`git commit -m 'Add some AmazingFeature'`)
4. Push a la rama (`git push origin feature/AmazingFeature`)
5. Abre un Pull Request


## Autores

- **Luis Angel Rodriguez** - *Desarrollo inicial* - [@LuisAngel832](https://github.com/LuisAngel832)

## Agradecimientos

- Spring Boot Team
- Comunidad Open Source

---

<p align="center">
  Hecho con Spring Boot
</p>

<p align="center">
  <a href="#taskflow-api">Volver arriba</a>
</p>
