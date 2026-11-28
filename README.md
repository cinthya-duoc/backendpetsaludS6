# Backend Clínica PetSalud – Seguridad y pruebas unitarias

Backend de la Clínica Veterinaria **PetSalud** desarrollado para la asignatura **Desarrollo Backend II (PBY2202)** de Duoc UC Online.

El proyecto integra la seguridad de Semana 3 y las pruebas desarrolladas en las semanas 4 y 5. La rama `pruebas-semana6` amplía la validación de citas, expedientes médicos, mascotas y ventas, con pruebas de negocio, validaciones del modelo, autorización por método y seguridad HTTP.

La carpeta local de trabajo se llama `backendpetsaludS6`. El repositorio en GitHub conserva por ahora el nombre `backendpetsaludS4`; su cambio de nombre está pendiente.

Controles de seguridad implementados:

- **Autorización a nivel de objeto:** cada cliente solo puede ver y modificar *sus* datos (usuario, mascotas, citas, historial médico, compras, notificaciones y recompensas), aunque cambie los ids de la URL.
- **JWT reforzado:** el token incluye id único (`jti`), emisor (`iss`) y audiencia (`aud`), y se validan en cada petición.
- **Validación de entradas** con listas blancas (`@Pattern`, `@Size`, `@Min`, `@Max`...) contra inyección SQL y XSS.
- **Errores uniformes en JSON** (400, 401, 403, 404, 409, 429, 500) sin exponer detalles internos.
- **Secretos fuera del código** en un archivo `.env` que no se sube al repositorio.
- **Monitoreo de actividad sospechosa** en un log y **bloqueo del login** tras 5 intentos fallidos.
- **Pruebas automatizadas:** suite JUnit y Mockito, reporte JaCoCo y colección de Postman para comprobaciones de la API.

---

## Tecnologías

| Tecnología | Versión |
|---|---|
| Java | 17 o superior |
| Spring Boot | 3.3.6 |
| Spring Security | 6.3 |
| Spring Data JPA / Hibernate | 6.5 |
| Bean Validation (`spring-boot-starter-validation`) | 3.x |
| jjwt (Java JWT) | 0.12.6 |
| MySQL | 8 (aplicación) |
| H2 | Base en memoria, alcance `test` |
| JUnit Jupiter y Mockito | Incluidos mediante `spring-boot-starter-test` (alcance `test`) |
| Spring Security Test | Alcance `test` |
| JaCoCo | 0.8.13 |
| Lombok | — |
| Maven (wrapper incluido) | — |

---

## Requisitos previos

- Java 17 o superior (`java -version`)
- MySQL 8 en ejecución (instalado localmente o en Docker)
- Postman, para ejecutar la colección de pruebas

---

## Instalación y ejecución

### 1. Ubicarse en el proyecto

Si ya tienes el proyecto en este equipo, abre una terminal y ejecuta:

```bash
cd /Users/lil/Instituto/backendpetsaludS6
```

Para una instalación nueva desde GitHub, una vez publicada la rama de Semana 6:

```bash
git clone --branch pruebas-semana6 https://github.com/cinthya-duoc/backendpetsaludS4.git backendpetsaludS6
cd backendpetsaludS6
```

### 2. Preparar MySQL

Inicia MySQL antes de levantar la API. La suite de pruebas usa H2 para cargar el contexto y no requiere MySQL. Este entorno utiliza **`letrasypapeles_db`**: el nombre de la base no necesita coincidir con el del proyecto.

Si esa base ya existe y tienes una cuenta con permisos, conserva ambas. Solo para una instalación nueva, ejecuta en la consola MySQL con una cuenta administradora:

```sql
CREATE DATABASE IF NOT EXISTS letrasypapeles_db
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'petsalud_app'@'localhost' IDENTIFIED BY 'REEMPLAZAR_POR_UNA_CLAVE';
GRANT ALL PRIVILEGES ON letrasypapeles_db.* TO 'petsalud_app'@'localhost';
```

El nombre de usuario es un ejemplo y debe coincidir con `DB_USER`. No repitas `CREATE USER` si la cuenta ya existe. Estos permisos permiten la creación de tablas en el entorno local de desarrollo.

### 3. Configurar los secretos

Si ya tienes un `.env` funcional, consérvalo. Para una instalación nueva, copia `.env.example` como `.env` en la raíz del proyecto y completa:

```properties
DB_USER=petsalud_app
DB_PASSWORD=REEMPLAZAR_POR_LA_CLAVE_DE_MYSQL
JWT_SECRET=REEMPLAZAR_POR_UNA_CLAVE_BASE64_DE_32_BYTES
```

En macOS o Linux puedes generar una clave JWT con:

```bash
openssl rand -base64 32
```

Copia el resultado en `JWT_SECRET`. Spring importa el archivo mediante `spring.config.import`; no hace falta ejecutar `source .env` en la terminal. El archivo `.env` contiene secretos y queda excluido de Git.

### 4. Preparar las tablas e iniciar la aplicación

Para una instalación nueva, selecciona la base y ejecuta los scripts de seguridad **en la consola MySQL**, antes de iniciar la API:

```sql
USE letrasypapeles_db;
SOURCE /Users/lil/Instituto/backendpetsaludS6/src/main/resources/db/jwt-revocations.sql;
SOURCE /Users/lil/Instituto/backendpetsaludS6/src/main/resources/db/login-attempts.sql;
```

Ajusta las rutas si clonaste el proyecto en otro lugar. Los scripts usan `CREATE TABLE IF NOT EXISTS`. La cuenta de la API necesita leer, insertar, actualizar y borrar en `jwt_revocations` y `auth_login_attempts`. Todas las instancias deben usar la misma base para compartir revocaciones y bloqueos.

En la **terminal de macOS**, desde la raíz del proyecto, inicia la aplicación así:

```bash
cd /Users/lil/Instituto/backendpetsaludS6
export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
export SPRING_DATASOURCE_URL='jdbc:mysql://localhost:3306/letrasypapeles_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
mvn spring-boot:run
```

`application.properties` conserva `petsalud_db` como valor predeterminado. El `export SPRING_DATASOURCE_URL` lo reemplaza por `letrasypapeles_db` en esta terminal. **Repite los dos comandos `export` al abrir una terminal nueva** antes de iniciar la API o ejecutar la suite completa. No uses `SPRING_JPA_HIBERNATE_DDL_AUTO=none` para la primera creación de tablas: al iniciar normalmente, Hibernate utiliza `update`.

Espera el mensaje `Started BackendpetsaludApplication`. La API estará disponible en `http://localhost:8080` y el log en `logs/petsalud.log`. Mantén esa terminal abierta mientras utilizas Postman y detén la aplicación con `Ctrl+C` cuando termines.

También puedes usar `./mvnw spring-boot:run` en macOS/Linux (antes, `chmod +x mvnw`) o `mvnw.cmd spring-boot:run` en Windows, configurando Java y la URL de la base en ese entorno.

### 5. Crear los usuarios de prueba

El registro público siempre asigna el rol `CLIENTE`. Para tener un gerente y un empleado:

1. Registrar ambos usuarios con `POST /api/usuarios/registro`:
   - `gerente@petsalud.cl` / `Gerente123`
   - `empleado@petsalud.cl` / `Empleado123`
2. Cambiar sus roles directamente en la base de datos:

```sql
UPDATE letrasypapeles_db.usuarios SET rol = 'ADMIN'  WHERE email = 'gerente@petsalud.cl';
UPDATE letrasypapeles_db.usuarios SET rol = 'VETERINARIO' WHERE email = 'empleado@petsalud.cl';
```

---

## Cómo funciona la seguridad

1. **Login:** el usuario envía email y contraseña a `POST /auth/login`. Spring Security busca la cuenta en MySQL (`UsuarioDetailsService`) y compara la contraseña con **BCrypt**.
2. **Token:** si es correcta, `JwtUtil` entrega un **token JWT** firmado con HS256, válido por **15 minutos**, con los claims `jti`, `iss` (`petsalud-api`), `aud` (`petsalud-clientes`), `sub` (email), `iat`, `exp` y una versión derivada de las credenciales.
3. **Cada petición:** el cliente envía `Authorization: Bearer <token>`. `JwtAuthFilter` valida firma, emisor, audiencia, vencimiento y revocación por `jti`. Verifica también que la contraseña no haya cambiado y carga al usuario con su rol.
4. **Autorización por rol:** `SecurityConfig` decide qué rol puede usar cada ruta.
5. **Autorización por propiedad:** `@PreAuthorize` junto con el componente `Propiedad` verifica en la base de datos que el recurso pedido pertenezca al usuario logueado.

```java
@PreAuthorize("hasAnyAuthority('VETERINARIO','ADMIN') or @propiedad.esDuenoDeMascota(#id, authentication)")
@GetMapping("/{id}")
public ResponseEntity<Mascota> obtenerMascotaPorId(@PathVariable Long id) { ... }
```

### Respuestas de error

Todos los errores usan el mismo formato JSON:

```json
{
  "timestamp": "2026-11-06T12:30:24.220161200Z",
  "status": 401,
  "error": "Unauthorized",
  "message": "Token inválido o expirado",
  "path": "/api/usuarios/1"
}
```

| Código | Cuándo ocurre |
|---|---|
| `400 Bad Request` | Datos inválidos (falla una validación), JSON mal formado o parámetro faltante |
| `401 Unauthorized` | Sin token, token alterado o vencido, o email/contraseña incorrectos en el login |
| `403 Forbidden` | El rol no tiene permiso o el recurso pertenece a otra persona |
| `404 Not Found` | El recurso no existe (solo se informa al personal) |
| `409 Conflict` | El email ya está registrado |
| `429 Too Many Requests` | Login bloqueado por 15 minutos tras 5 intentos fallidos |
| `500 Internal Server Error` | Error inesperado (mensaje genérico; el detalle queda solo en el log) |

> Si un **cliente** pide un recurso que no existe, recibe `403` (igual que si fuera de otra persona). Así no puede descubrir qué ids existen probando números.

---

## Roles y permisos

| Rol | Descripción |
|---|---|
| *Visitante* (sin login) | Solo puede registrarse e iniciar sesión |
| `CLIENTE` | Dueño de mascotas. Accede únicamente a sus propios datos y al catálogo de productos |
| `VETERINARIO` | Personal clínico. Consulta clientes y mascotas, gestiona expedientes médicos y el estado de las citas |
| `ADMIN` | Administración. Acceso total: usuarios, productos e inventario, ventas, notificaciones, recompensas y eliminaciones |

---

## Endpoints

**Propio** = el cliente solo puede usarlo con sus propios datos (verificado con `@PreAuthorize` y `Propiedad`).

### Públicos

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/api/usuarios/registro` | Registrar un usuario (siempre rol CLIENTE) |
| POST | `/auth/login` | Iniciar sesión y obtener el token |

### Sesión autenticada

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/auth/logout` | Revocar el JWT presentado en `Authorization` y responder `204` |

### Usuarios y mascotas

| Método | Ruta | CLIENTE | VETERINARIO | ADMIN |
|---|---|---|---|---|
| GET | `/api/usuarios` | — | — | ✅ |
| GET | `/api/usuarios/{id}` | Propio | ✅ | ✅ |
| PUT | `/api/usuarios/{id}` | Propio | — | ✅ |
| DELETE | `/api/usuarios/{id}` | — | — | ✅ |
| POST | `/api/mascotas/propietario/{propietarioId}` | Propio | ✅ | ✅ |
| GET | `/api/mascotas/propietario/{propietarioId}` | Propio | ✅ | ✅ |
| GET / PUT | `/api/mascotas/{id}` | Propio | ✅ | ✅ |
| DELETE | `/api/mascotas/{id}` | — | — | ✅ |

`PUT /api/usuarios/{id}` solo modifica nombre, apellido, teléfono y dirección (DTO `ActualizarUsuarioRequest`). No es posible cambiar el rol, el email ni la contraseña por esta vía.

### Citas y expedientes médicos

| Método | Ruta | CLIENTE | VETERINARIO | ADMIN |
|---|---|---|---|---|
| POST | `/api/citas?mascotaId=&veterinarioId=&fechaHora=&motivo=` | Propio | ✅ | ✅ |
| GET | `/api/citas/{id}` | Propio | ✅ | ✅ |
| GET | `/api/citas/mascota/{mascotaId}` | Propio | ✅ | ✅ |
| PUT | `/api/citas/{id}/estado` | — | ✅ | ✅ |
| GET | `/api/citas/veterinario/{veterinarioId}` | — | ✅ | ✅ |
| GET | `/api/citas/entre-fechas?inicio=&fin=` | — | ✅ | ✅ |
| DELETE | `/api/citas/{id}` | — | — | ✅ |
| GET | `/api/expedientes/mascota/{mascotaId}` | Propio | ✅ | ✅ |
| POST | `/api/expedientes?mascotaId=&veterinarioId=` | — | ✅ | ✅ |
| GET | `/api/expedientes/{id}` | — | ✅ | ✅ |
| DELETE | `/api/expedientes/{id}` | — | — | ✅ |

### Productos y ventas

| Método | Ruta | CLIENTE | VETERINARIO | ADMIN |
|---|---|---|---|---|
| GET | `/api/productos`, `/api/productos/{id}`, `/api/productos/categoria?categoria=` | ✅ | ✅ | ✅ |
| POST / PUT | `/api/productos`, `/api/productos/{id}` | — | — | ✅ |
| GET | `/api/productos/stock-bajo?cantidad=` | — | — | ✅ |
| DELETE | `/api/productos/{id}` | — | — | ✅ |
| POST | `/api/ventas?usuarioId=` | Propio | ✅ | ✅ |
| GET | `/api/ventas/{id}` | Propio | ✅ | ✅ |
| GET | `/api/ventas/usuario/{usuarioId}` | Propio | ✅ | ✅ |
| GET | `/api/ventas` | — | — | ✅ |

### Notificaciones y recompensas

| Método | Ruta | CLIENTE | VETERINARIO | ADMIN |
|---|---|---|---|---|
| POST | `/api/notificaciones/usuario/{usuarioId}` | — | — | ✅ |
| GET | `/api/notificaciones/{id}` | Propio | — | ✅ |
| GET | `/api/notificaciones/usuario/{usuarioId}` y `/no-leidas` | Propio | — | ✅ |
| PUT | `/api/notificaciones/{id}/leida` | Propio | — | ✅ |
| POST | `/api/recompensas/usuario/{usuarioId}` | — | — | ✅ |
| GET | `/api/recompensas/{id}` | Propio | — | ✅ |
| GET | `/api/recompensas/usuario/{usuarioId}` | Propio | — | ✅ |
| DELETE | `/api/notificaciones/{id}`, `/api/recompensas/{id}` | — | — | ✅ |

---

## Validación de entradas

Las reglas están en las entidades, en los DTO y en los parámetros de los controladores. Las expresiones reutilizables están en `validation/Patrones.java` y funcionan como **listas blancas**: definen qué caracteres se aceptan y rechazan el resto con `400`.

| Patrón | Acepta | Se usa en |
|---|---|---|
| `NOMBRE` | Solo letras (con tildes y ñ), separadas por espacio o guion | Nombres, apellidos, especie, raza, categoría |
| `TEXTO_SEGURO` | Texto libre **sin** `` < > " ' ` ; \ `` ni `--` | Dirección, descripciones, diagnósticos, mensajes, motivo de la cita |
| `TELEFONO` | `+` opcional y 8 a 12 dígitos | Teléfono |
| `PASSWORD` | 8 a 72 caracteres, con letras y números, sin espacios | Contraseña |

Además: `@Email`, `@Size`, `@Min`/`@Max` (stock, puntos), `@DecimalMin`/`@Digits` (precio), `@PastOrPresent` (fecha de nacimiento) y `@FutureOrPresent` (fecha de la cita).

**Ejemplo (XSS):** registrarse con `"nombre": "<script>alert(1)</script>"` responde `400` con `"nombre: Solo puede contener letras"`.

---

## Monitoreo de actividad sospechosa

MySQL guarda los intentos en `auth_login_attempts` bajo una clave derivada del correo canónico y la IP de la conexión. Se cuentan los fallos de los últimos 15 minutos. El quinto fallo responde `401` y activa un bloqueo de 15 minutos desde ese momento. Los siguientes intentos reciben `429`, incluso con la contraseña correcta. Un login exitoso antes del bloqueo elimina el contador. La hora y el bloqueo de fila de MySQL mantienen un conteo común entre instancias. Un proceso programado limpia registros vencidos.

`ActividadSospechosaService` escribe en el log con el nombre `SEGURIDAD` (en la consola y en `logs/petsalud.log`):

| Evento | Significado |
|---|---|
| `LOGIN_FALLIDO` | Email o contraseña incorrectos (con contador `n/5`) |
| `CUENTA_BLOQUEADA` | Se alcanzaron 5 fallos en 15 minutos |
| `LOGIN_RECHAZADO_POR_BLOQUEO` | Intento de login mientras la cuenta está bloqueada (responde `429`) |
| `LOGIN_EXITOSO` | Login correcto; reinicia el contador |
| `TOKEN_INVALIDO` | Token alterado, vencido o de un usuario eliminado |
| `ACCESO_SIN_TOKEN` | Petición a una ruta protegida sin token |
| `ACCESO_DENEGADO` | El rol no alcanza o el recurso pertenece a otra persona |

Ejemplo:

```
WARN ... SEGURIDAD : LOGIN_FALLIDO email=ge***@petsalud.cl ip=0:0:0:0:0:0:0:1 intentos=5/5
WARN ... SEGURIDAD : CUENTA_BLOQUEADA email=ge***@petsalud.cl ip=0:0:0:0:0:0:0:1 minutos=15
WARN ... SEGURIDAD : ACCESO_DENEGADO usuario=cl***@petsalud.cl ip=0:0:0:0:0:0:0:1 metodo=GET ruta=/api/usuarios
```

Cuidados del registro:

- Nunca se guardan contraseñas ni tokens.
- El email se oculta parcialmente.
- Se eliminan los saltos de línea de los datos recibidos, para evitar *log injection*.
- La IP se toma de la conexión real, no del encabezado `X-Forwarded-For`, que el cliente puede falsificar.

---

## Pruebas automatizadas y cobertura — Semana 6

Las clases están en `src/test/java/com/petsalud/backendpetsalud/`, organizadas por capa. `spring-boot-starter-test` incorpora JUnit Jupiter y Mockito con alcance `test`; `spring-security-test` aporta identidades de prueba y soporte de seguridad. No es necesario declarar versiones independientes de JUnit y Mockito.

### Qué se verifica

| Área | Escenarios principales |
|---|---|
| Citas | Fecha obligatoria y no pasada, estado inicial `Agendada`, mascota y propietario existentes, propietario con ID, profesional `VETERINARIO`, conflictos de horario, estados permitidos, consultas y eliminación |
| Expedientes | Asociación con mascota y empleado, fecha, campos clínicos obligatorios, límite de 1000 caracteres, texto permitido, consultas y eliminación |
| Mascotas | Registro con propietario existente, actualización conservando propietario, citas y expedientes, consultas y eliminación |
| Ventas | Total con `BigDecimal`, distintas escalas, productos y usuario asociados, ficha completa, listas nulas o vacías, stock agotado y validación de todo el stock antes de descontar |
| Autorización | Accesos propios y ajenos, permisos de `CLIENTE`, `VETERINARIO` y `ADMIN`, restricciones de creación, consulta y eliminación |
| Seguridad HTTP | Respuestas `401`, `403`, `400` y `200`; filtro JWT, token revocado, identidad del empleado y listado general de ventas reservado a ADMIN |
| JWT real | Firma correcta e incorrecta, expiración, emisor, audiencia y cambio de credenciales, usando claves exclusivas de prueba |

Los nombres `veterinarioId` y `veterinario` se conservan en el modelo y la API. El profesional asignado debe tener rol `VETERINARIO`; `ADMIN` representa al perfil administrativo. El permiso de quien solicita una operación es distinto del rol de la persona asignada al registro.

### Ejecutar las pruebas

Para comprobar una clase aislada, por ejemplo:

```bash
mvn -Dtest=ExpedienteMedicoServiceImplTest test
mvn -Dtest=MascotaServiceImplTest test
mvn -Dtest=VentaServiceImplTest test
mvn -Dtest=JwtUtilTest test
mvn -Dtest=ExpedienteMedicoHttpTest test
```

`ExpedienteMedicoHttpTest` cubre solicitudes HTTP de expedientes y del listado general de ventas. MockMvc usa la cadena de seguridad y el filtro reales, con servicios y dependencias simulados; `JwtUtilTest` prueba por separado la validación criptográfica real.

Para la **ejecución completa, los reportes y la comprobación del umbral**, ejecuta desde la raíz:

```bash
export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
env -u SPRING_DATASOURCE_URL -u SPRING_JPA_HIBERNATE_DDL_AUTO mvn clean verify
```

`BackendpetsaludApplicationTests` activa el perfil `test`, definido en `src/test/resources/application-test.properties`. Usa `jdbc:h2:mem:petsalud_test`, usuario `sa`, una clave JWT artificial de prueba y `ddl-auto=create-drop`. No requiere MySQL ni sus credenciales para cargar el contexto. Las variables se retiran solo para este comando para que no sobrescriban la configuración H2; el entorno habitual de la terminal se conserva. No hace falta iniciar la API.

Para verificar únicamente el contexto:

```bash
env -u SPRING_DATASOURCE_URL -u SPRING_JPA_HIBERNATE_DDL_AUTO mvn -Dtest=BackendpetsaludApplicationTests test
```

H2 se utiliza únicamente en pruebas. La API normal sigue utilizando MySQL y `letrasypapeles_db` con los comandos de instalación. El modo de compatibilidad MySQL de H2 no demuestra que funcionen los scripts y consultas específicos de MySQL, ni sustituye pruebas de integración sobre ese motor.

### Resultados verificados

La ejecución completa del **28 de noviembre de 2026**, tras aplicar el feedback de Semana 5, registró **189 pruebas, 0 fallos, 0 errores y 0 omitidas**. Los casos parametrizados cuentan como ejecuciones independientes. Incluye las pruebas conservadas de las semanas anteriores y las incorporaciones de Semana 6.

| Clase | Ejecuciones |
|---|---:|
| `BackendpetsaludApplicationTests` | 1 |
| `CitaControllerTest` | 8 |
| `CitaPermisosTest` | 3 |
| `ExpedienteMedicoHttpTest` | 11 |
| `ExpedienteMedicoPermisosTest` | 13 |
| `MascotaPermisosTest` | 11 |
| `UsuarioControllerTest` | 3 |
| `UsuarioRegistroTest` | 4 |
| `VentaPermisosTest` | 9 |
| `ExpedienteMedicoValidacionTest` | 19 |
| `UsuarioMascotaTest` | 9 |
| `UsuarioValidacionTest` | 10 |
| `JwtUtilTest` | 6 |
| `PropiedadMascotaTest` | 5 |
| `PropiedadTest` | 3 |
| `CitaServiceImplTest` | 23 |
| `ExpedienteMedicoServiceImplTest` | 11 |
| `MascotaServiceImplTest` | 9 |
| `UsuarioServiceImplTest` | 8 |
| `VentaServiceImplTest` | 23 |

### Reportes y cobertura

JaCoCo 0.8.13 conecta su agente con `prepare-agent` y genera reportes mediante `report` en la fase `verify`. Ejecutar únicamente `mvn test` no actualiza el HTML configurado para esa fase.

Después de la ejecución completa, abre en macOS:

```bash
open target/site/jacoco-semana6/index.html
```

| Reporte | Ubicación |
|---|---|
| Semana 6, citas, expedientes, mascotas y ventas | `target/site/jacoco-semana6/index.html` |
| Resultados XML y texto de Maven Surefire | `target/surefire-reports/` |
| Semana 5, citas y usuarios | `target/site/jacoco-citas-usuarios/index.html` |
| Semana 4, usuarios y ventas | `target/site/jacoco-usuarios-ventas/index.html` |

El resultado final de Semana 6 es **100 % de líneas (158/158) y 100 % de ramas (46/46)**. El alcance comprende exactamente:

- `CitaController` y `CitaServiceImpl`.
- `ExpedienteMedicoController` y `ExpedienteMedicoServiceImpl`.
- `MascotaController` y `MascotaServiceImpl`.
- `VentaController` y `VentaServiceImpl`.

**No es el 100 % de todo el backend.** JWT, propiedad, entidades y configuración de seguridad tienen pruebas, pero no forman parte del porcentaje de este reporte. Las columnas de instrucciones, ramas y líneas representan métricas diferentes. La ejecución `verificar-cobertura-semana6` de JaCoCo exige en `verify` una proporción de líneas cubiertas mínima de `0.80`, mediante `check`. La regla `BUNDLE` evalúa el conjunto de estas ocho clases, no cada clase individual. Si la cobertura conjunta baja del 80 %, `mvn verify` falla. `mvn test` no ejecuta esta comprobación.

Como antecedente, la entrega de Semana 5 registró 82 pruebas y 83,2 % de líneas en su propio alcance de cuatro clases de citas y usuarios. No debe compararse directamente con el porcentaje de Semana 6, que selecciona otras ocho clases. Los reportes anteriores se regeneran con el código actual y pueden diferir de sus resultados históricos.

Las evidencias finales posteriores al feedback son `S6_54_feedback_suite_completa_h2.png`, `S6_55_feedback_jacoco_umbral_80.png` y `S6_56_feedback_cobertura_final.png` en el material del informe. Conserva las capturas fuera del repositorio si no forman parte del código entregado. Revisa estas métricas después de cada modificación funcional.

### Mejoras derivadas de las pruebas

1. **Profesional del expediente:** se detectó que una cuenta CLIENTE podía quedar asociada como profesional. El servicio ahora exige `VETERINARIO` y rechaza también ADMIN y rol nulo. Esto es independiente de que ADMIN tenga permiso para solicitar la creación.
2. **Stock parcial:** se detectó que un producto disponible podía descontarse antes de descubrir otro agotado. Ahora se valida el stock de todos los productos antes de comenzar los descuentos.

### Feedback de Semana 5 incorporado

- **Roles del enunciado:** el código y las pruebas usan `CLIENTE`, `VETERINARIO` y `ADMIN`. Se adaptó la base local desde los nombres anteriores EMPLEADO y GERENTE y se verificó el enum de MySQL. Una copia antigua de la base debe migrar esos valores antes de iniciar esta versión; Hibernate no convierte automáticamente las cuentas existentes.
- **Fechas en el servicio:** `agendarCita` rechaza fechas nulas o pasadas antes de consultar repositorios. Dos ejecuciones nuevas comprueban el mensaje y la ausencia de consultas.
- **Contexto independiente de MySQL:** perfil `test`, dependencia H2 con alcance `test` y esquema temporal creado y eliminado durante las pruebas.
- **Cobertura exigida automáticamente:** JaCoCo `check` exige el mínimo del 80 % de líneas en las ocho clases declaradas.

### Alcance y límites de las evidencias

- Las pruebas de servicio usan repositorios simulados: comprueban reglas, asociaciones y llamadas, sin demostrar persistencia real ni cascadas JPA en MySQL.
- Las pruebas del modelo utilizan un Validator real. Las HTTP comprueban además el rechazo de un expediente sin diagnóstico y la aceptación de un cuerpo completo. No todas las llamadas directas al controlador activan `@Valid` o la cadena de seguridad.
- Las pruebas de permisos activan `@PreAuthorize` con identidades simuladas. La lógica real de propiedad se prueba por separado. Las pruebas HTTP del filtro simulan el validador JWT y el almacenamiento de revocaciones; no demuestran persistencia de revocaciones tras reinicios.
- El chequeo previo de stock evita el descuento por otro producto agotado, pero no garantiza rollback si falla un guardado ni resuelve ventas concurrentes. Faltan pruebas de integración y mecanismos transaccionales y de concurrencia adecuados.
- La disponibilidad de citas compara fecha y hora exactas; no modela intervalos de duración ni evita por sí sola reservas simultáneas entre instancias.
- `cancelarCita` elimina el registro mediante `deleteById`. Cambiar el estado a `Cancelada` conserva la cita: son operaciones diferentes.
- Un porcentaje de cobertura alto no demuestra ausencia de defectos ni cobertura de todos los escenarios posibles.

---

## Pruebas con Postman

La colección corresponde a la etapa de Semana 3. Después del cambio de roles, revisa sus datos y aserciones para usar `VETERINARIO` y `ADMIN`, y vuelve a ejecutarla antes de afirmar un resultado actual. Los nombres de variables como `emailGerente` y `emailEmpleado` son identificadores históricos de la colección.

La colección `postman/PetSalud_S3_Pruebas_Propiedad.postman_collection.json` tiene 41 peticiones ordenadas en 6 carpetas:

| Carpeta | Qué prueba |
|---|---|
| 0. Preparación | Login del gerente y del empleado; registro y login de dos clientes de prueba (A y B) y sus mascotas |
| 1. Usuarios | A ve y edita solo su usuario; intento de subirse a ADMIN (el rol se mantiene CLIENTE) |
| 2. Mascotas | A no ve ni edita la mascota de B; mascota inexistente: `403` para el cliente y `404` para el empleado |
| 3. Citas | A agenda citas solo para sus mascotas |
| 4. Historial médico | A ve el historial de su mascota; B no puede; un cliente no crea expedientes |
| 5. Compras, notificaciones y recompensas | Un cliente no compra a nombre de otro ni ve datos ajenos |

**Cómo ejecutarla:**

1. Postman → **Import** → seleccionar el archivo `.json`.
2. Revisar las variables de la colección `emailGerente`/`claveGerente` y `emailEmpleado`/`claveEmpleado` (deben ser usuarios existentes, ver paso 5 de la instalación).
3. Clic derecho en la colección → **Run collection** → **Run**.

Los tokens e ids se guardan automáticamente en variables. El resultado esperado documentado en la etapa original fue **43 pruebas aprobadas, 0 fallidas**; no corresponde a una nueva ejecución de Semana 6.

---

## Estructura del proyecto

```
src/main/java/com/petsalud/backendpetsalud/
├── controller/          # Endpoints REST con @PreAuthorize y @Valid (incluye AuthController)
├── dto/                 # LoginRequest, AuthResponse, ActualizarUsuarioRequest, ErrorResponse
├── entity/              # Entidades JPA con validaciones y enum Rol
├── exception/           # GlobalExceptionHandler, EmailDuplicadoException, CuentaBloqueadaException
├── jwt/                 # JwtUtil (crear/validar tokens) y JwtAuthFilter
├── repository/          # Repositorios Spring Data JPA (consultas parametrizadas)
├── security/            # SecurityConfig, Propiedad, UsuarioDetails(Service), manejadores 401/403
│   └── monitor/         # ActividadSospechosaService (log de seguridad y bloqueo)
├── service/             # Lógica de negocio
└── validation/          # Patrones (expresiones regulares reutilizables)
src/test/java/com/petsalud/backendpetsalud/
├── controller/          # Respuestas, permisos y pruebas HTTP de seguridad
├── entity/              # Validaciones de usuarios, mascotas y expedientes
├── jwt/                 # Firma, claims y credenciales con JwtUtil real
├── security/            # Comportamiento real de Propiedad con repositorios simulados
└── service/             # Reglas de citas, expedientes, mascotas, usuarios y ventas
postman/                 # Colección de pruebas de Postman
.env.example             # Plantilla de variables secretas (el .env real no se sube)
```

---

## CORS y encabezados de seguridad

Para un frontend que llama a la API desde otro origen, agrega `APP_CORS_ALLOWED_ORIGINS` al archivo `.env`. El valor es una lista de orígenes separados por comas, con esquema, host y puerto cuando corresponde. Por ejemplo, `APP_CORS_ALLOWED_ORIGINS=http://localhost:5173,https://app.example.com`. Una lista vacía bloquea las peticiones de navegador desde otros orígenes.

La política aplica a `/auth/**` y `/api/**`. Permite GET, POST, PUT y DELETE con los encabezados de solicitud `Authorization` y `Content-Type`. El navegador puede enviar un preflight sin token para comprobar la política. La solicitud protegida posterior requiere su Bearer.

La API JSON usa una CSP que bloquea la carga de recursos, la URL base, los formularios y el uso en marcos. HSTS se envía por HTTPS durante un año y aplica al host de la API. `Referrer-Policy: no-referrer` evita enviar la URL de origen.

| Escenario | Resultado esperado |
|---|---|
| Preflight desde un origen configurado, con método PUT y encabezados permitidos | `200` y `Access-Control-Allow-Origin` con el origen solicitado |
| Preflight desde un origen ajeno o con un método fuera de la política | `403` |
| Respuesta HTTPS de la API | `Content-Security-Policy`, `Strict-Transport-Security` y `Referrer-Policy` |

## Revocación y renovación del JWT

`POST /auth/logout` guarda en MySQL el `jti` y el vencimiento del token presentado. Todas las instancias que comparten esa base rechazan el token con `401`, incluso después de reiniciar. Los registros vencidos se limpian cada cinco minutos.

Para renovar la sesión, vuelve a autenticarte en `POST /auth/login`. La vigencia corta limita la exposición de un token y volver a pedir credenciales evita mantener otro token de larga duración. `JWT_EXPIRATION_MS` permite reducir la vigencia a partir de un segundo. Todas las instancias deben compartir la clave de firma, el emisor y la audiencia.

Ante una contraseña comprometida, actualízala para invalidar los JWT anteriores de esa cuenta. Si se compromete la clave de firma, rótala en todas las instancias para invalidar todos los JWT previos.

| Escenario | Resultado esperado |
|---|---|
| Cerrar sesión con un JWT vigente | `204`; la tabla conserva su `jti` hasta la expiración |
| Reutilizar el token revocado en otra instancia o tras un reinicio | `401` |
| Usar otro JWT vigente de la misma cuenta después del cierre de sesión | La solicitud sigue autorizada según el rol |
| Reutilizar un JWT después de cambiar la contraseña de su cuenta | `401` |

En la verificación local, dos instancias conectadas al mismo MySQL rechazaron con `401` el JWT revocado. El rechazo persistió tras reiniciar una instancia. También se comprobó que un segundo JWT siguió activo tras cerrar la primera sesión y dejó de funcionar después de cambiar la contraseña.

## Medidas de seguridad implementadas

| Amenaza | Medida |
|---|---|
| Acceso a datos de otros clientes (OWASP API1 – BOLA) | `@PreAuthorize` + `Propiedad`; `403` también para ids inexistentes |
| Escalamiento de privilegios | Rol `CLIENTE` forzado en el registro; DTO sin campo `rol` en la actualización; reglas por rol en ruta y método |
| Inyección SQL | Spring Data JPA con consultas parametrizadas + validación de entradas |
| XSS | Listas blancas que rechazan `< > " ' ;`; respuestas JSON; CSP explícita, `X-Content-Type-Options` y `X-Frame-Options` |
| CSRF | API sin estado (`STATELESS`) con token en el encabezado `Authorization`, sin cookies; por eso CSRF está deshabilitado |
| Fuerza bruta | Bloqueo de 15 minutos tras 5 intentos fallidos (`429`) |
| Token alterado o falso | Firma HS256 + verificación de emisor, audiencia, vigencia de 15 minutos y revocación por `jti` |
| Exposición de datos | Contraseña `WRITE_ONLY` (nunca se devuelve); `@JsonIgnore` en relaciones; errores genéricos; emails ocultos en el log |
| Exposición de secretos | Clave JWT y credenciales en `.env` (excluido de Git) |

## Matriz de verificación del feedback

| Control | Escenario probado | Resultado observado |
|---|---|---|
| Ventas y propiedad | Lista vacía con el ID propio. Cliente con una lista válida intenta comprar para otro usuario. | `400` y `403`, respectivamente. |
| Citas y expedientes | Cliente y empleado cambian el estado de una cita. Cliente consulta historiales propios y ajenos. Empleado y gerente intentan borrar un expediente. | Cita `403` para cliente y `200` para empleado, con estado persistido. Historial propio `200` y ajeno `403`. Borrado `403` para empleado y `204` para gerente. |
| CORS y encabezados | Preflight permitido y preflights con origen, método o encabezado ajeno. Solicitud HTTPS. | `200` para el permitido y `403` para los demás. CSP, HSTS y `Referrer-Policy` presentes por HTTPS. |
| Revocación de JWT | Logout y reutilización del mismo token en dos instancias, incluida una reiniciada. Cambio de contraseña. | Logout `204`; token revocado `401` en ambas instancias. Tokens anteriores al cambio de contraseña recibieron `401`. |
| Bloqueo de login | Ocho intentos simultáneos repartidos entre dos instancias sobre la misma cuenta e IP. Reinicio con bloqueo vigente y simulación del vencimiento. | Cinco `401` y tres `429`. MySQL conservó cinco fallos y el bloqueo sobrevivió al reinicio. Al simular el vencimiento, la contraseña correcta volvió a dar `200`. |

## Limitaciones y mejoras futuras

- HTTPS obligatorio en producción.
- Rotación periódica de la clave JWT.

---

**Equipo:** Cinthya Guzmán, Mercedes Malandrino y Matías Suárez – Duoc UC Online, Analista Programador
