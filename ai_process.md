# AI Generation Process

> Documento de proceso para la prueba técnica de **Trycore Colombia** — Aplicación fullstack **EVM Tracker** (Earned Value Management / Gestión de Valor Ganado).
> Registra de principio a fin cómo se planificó, construyó, depuró y refinó el proyecto con asistencia de IA.

**Herramientas de IA utilizadas**

- **Google Gemini** — Planificación, roadmap, estrategia de Gitflow, diseño de arquitectura (Docker multi-stage), toma de decisiones y redacción de los "súper prompts".
- **Claude Code** — Asistente de codificación desde la terminal, con lectura de contexto del proyecto y aplicación directa de cambios. Usó la skill `/superpowers` en las fases iniciales de arquitectura y una skill personalizada `/angular-ios-hig` (diseño Angular + Human Interface Guidelines de iOS) en las fases de frontend.

**Stack final:** Java 21 · Spring Boot 3.3.4 · PostgreSQL 16 · Angular 17 (standalone) · PrimeNG/PrimeFlex · Docker (contenedor único multi-stage) · JaCoCo · OpenAPI/Swagger.

---

## 1. Objetivo Inicial

El propósito del proyecto es resolver la **prueba técnica de Trycore Colombia**: construir una aplicación web *fullstack* que permita gestionar **proyectos** y sus **actividades**, calculando automáticamente los indicadores de **Valor Ganado (EVM / Earned Value Management)** del estándar del PMI.

Desde los primeros mensajes se fijaron dos metas paralelas:

1. **Entregar el producto técnico**: un backend con la lógica matemática de EVM y un frontend que actúe como dashboard para que un líder de proyecto responda de un vistazo *"¿cómo va mi proyecto respecto a presupuesto y tiempo?"*.
2. **Cumplir los tres entregables que Trycore evalúa con mayor peso**: el repositorio con historial Gitflow estricto, el documento `AI_PROCESS.md` (prompts textuales, decisiones y aprendizaje de EVM) y un video de máximo 10 minutos.

Indicadores EVM a implementar por cada actividad, a partir de BAC (presupuesto total), % planificado, % completado y AC (costo real):

| Indicador | Nombre | Fórmula | Interpretación |
|-----------|--------|---------|----------------|
| PV | Planned Value | % Planificado × BAC | Trabajo que debería estar listo a la fecha |
| EV | Earned Value | % Completado × BAC | Valor del trabajo realmente realizado |
| CV | Cost Variance | EV − AC | >0 bajo presupuesto / <0 sobrepresupuesto |
| SV | Schedule Variance | EV − PV | >0 adelantado / <0 atrasado |
| CPI | Cost Performance Index | EV / AC | >1 eficiente / <1 gastando de más |
| SPI | Schedule Performance Index | EV / PV | >1 adelantado / <1 atrasado |
| EAC | Estimate at Completion | BAC / CPI | Costo total proyectado al finalizar |
| VAC | Variance at Completion | BAC − EAC | Variación proyectada al final |

Requisitos de calidad exigidos: cobertura de pruebas **≥ 80 %** sobre la capa de negocio, documentación OpenAPI/Swagger, manejo explícito de casos borde (p. ej. división por cero) y código limpio (convenciones de nombres, sin números/strings mágicos, lógica fuera de los controladores).

**Decisiones de partida (tomadas de forma independiente):**

- Nombrar el proyecto `evm-tracker` con sufijos de convención: `evm-tracker-api` (Spring Boot) y `evm-tracker-ui` (Angular).
- Empaquetar todo en un **contenedor único** mediante *Docker multi-stage build* (Angular se compila y se sirve como estáticos desde Spring Boot, en un solo `.jar`), con un contenedor aparte para PostgreSQL vía `docker-compose`.

---

## 2. Proceso e Iteraciones

El desarrollo avanzó por capas, de la infraestructura hacia la interfaz, con validación al cierre de cada etapa. Cada bloque se pensó primero con Gemini y luego se ejecutó con Claude Code.

### Fase 1 — Esqueleto e infraestructura

Se generó el *skeleton* (25 archivos): estructura `evm-tracker-api` / `evm-tracker-ui`, `Dockerfile` multi-stage de tres etapas (build UI con Node → build API con Maven + copia de `dist/` a `resources/static` → runtime con JRE Alpine), `docker-compose.yml` (app + PostgreSQL con healthcheck `pg_isready`), `application.yml` y `pom.xml`.

- **Decisión técnica:** paquete base `com.trycore.evmtracker` (inicialmente Claude lo derivó del email como `com.covalto.evmtracker` y se corrigió), Java 21 + Spring Boot 3.3.4, IDs `Long` autogenerados, Hibernate `ddl-auto: update`.
- **Mitigaciones aplicadas por la IA:** `.dockerignore` (evita copiar `node_modules`), healthcheck, usuario no-root, y `WebRoutingConfiguration` para reenviar rutas SPA a `index.html`.

### Fase 2 — Modelo de dominio

Entidades `Project` y `Activity`, repositorios JPA, y DTOs de request/response con validaciones.

- **Decisión — Lombok:** se descartó `@Data` en entidades y se usó `@Getter/@Setter/@Builder` + `@EqualsAndHashCode(onlyExplicitlyIncluded)`. Motivo: `@Data` sobre una relación bidireccional (`@OneToMany`/`@ManyToOne`) genera **recursión infinita** en `toString()` → `StackOverflowError`.
- **Decisión — precisión financiera:** `BigDecimal` en todos los montos y porcentajes; esquema `DECIMAL(19,4)` para dinero y `DECIMAL(5,2)` para porcentajes.
- **Decisión — clean code:** clase `DomainConstants` para centralizar límites de validación y eliminar números/strings mágicos.
- **Decisión — rendimiento:** `@ManyToOne(fetch = LAZY)` + `@EntityGraph` para evitar el problema N+1; `orphanRemoval = true` con métodos `addActivity()/removeActivity()` para sincronizar ambos lados de la relación.

### Fase 3 — Lógica de negocio EVM y pruebas

`EvmCalculationService` como servicio puro (sin BD), DTOs de métricas y suite JUnit 5.

- **Decisión — división por cero** (la más importante del dominio): `0/0 → 1.00` (rendimiento neutro, "En presupuesto"/"A tiempo"); `positivo/0 → null` ("No calculable"); si `CPI = 0`, entonces `EAC` y `VAC` también `null`. Un lado indefinido no arrastra al otro (si `AC=0` con `EV>0`, `CPI` queda `null` pero `SPI` se calcula normal).
- **Decisión — interpretaciones:** `Enum` (`CostPerformanceStatus`, `SchedulePerformanceStatus`) con código en inglés + etiqueta en español, en lugar de strings sueltos.
- **Decisión — consolidación de proyecto:** los índices consolidados **NO se promedian**; se suman los valores nominales (BAC, AC, PV, EV) de todas las actividades y se recalculan los índices desde esos totales (para no dar igual peso a una actividad de \$1.000 y a una de \$2.000).
- **Decisión — calidad:** JaCoCo atado a la fase `verify` con umbral `LINE COVEREDRATIO ≥ 0.80` que **rompe el build** si baja; `lombok.config` con `addLombokGeneratedAnnotation` para que el código generado no infle la métrica.

### Fase 4 — Capa REST

`ProjectService`/`ActivityService` (CRUD transaccional), mappers, `GlobalExceptionHandler`, controladores documentados con OpenAPI y test de integración con `@SpringBootTest` + MockMvc.

- **Decisión — mappers manuales** con `@Component` en vez de MapStruct: evita problemas del *annotation processor* con Lombok y da control total sobre la conversión de `BigDecimal`.
- **Decisión — base de datos de pruebas:** H2 en memoria + perfil `test` en lugar de Testcontainers, para no requerir Docker-in-Docker y mantener el pipeline rápido.
- **Decisión — seguridad de la API (previa a auth):** un recurso ajeno responde **404, no 403** (un 403 confirmaría que el id existe y permitiría mapear el portafolio).
- **Decisión — persistencia:** `update()` no llama a `save()` (el *dirty checking* dentro de `@Transactional` emite el UPDATE); `@Transactional(readOnly = true)` a nivel de clase.

### Fase 5 — Frontend Angular + PrimeNG

Componentes standalone, servicios HTTP, interceptor, ruta hija `/projects/:projectId`, gráfica comparativa PV/EV/AC.

- **Decisión — `EvmIndexTagComponent` con tres estados:** verde `≥1`, rojo `<1` y **neutro cuando el índice es `null`**. Pintar de rojo un "no calculable" mentiría sobre la salud del proyecto; se respeta el contrato del backend.
- **Decisión — recálculo:** tras crear/editar una actividad se recarga desde el backend en vez de recalcular EVM en el cliente (evita duplicar la lógica).
- **Decisión — build reproducible:** se generó `package-lock.json` y el Dockerfile pasó de `npm install` a `npm ci`. Esta fase **sí compiló de verdad** (`ng build` con `strict: true`, 0 errores).

### Fase 6 — Seguridad, RBAC y auditoría (ampliación independiente)

Sobre lo ya construido se añadió Spring Security + JWT, roles `ADMIN`/`GESTOR`, propiedad de proyectos y trazabilidad (43 archivos nuevos, 20 modificados).

- **Decisión — modelo:** entidad `Role` con relación `ManyToOne` (un rol por usuario).
- **Decisión — visibilidad:** un `GESTOR` ve un proyecto solo si es *owner* (regla que más adelante se flexibilizó, ver Fase 8).
- **Decisión — auditoría:** tabla `audit_logs` real escrita **desde el servicio** (no desde un `@EntityListener`, porque persistir durante un `flush` no es seguro y el detalle queda legible).
- **Decisión — token:** JWT en `localStorage` (pragmático para la prueba; se documentó el riesgo de XSS).
- **Decisión — endurecimiento:** cero credenciales quemadas; `application.yml` sin *defaults*, `${JWT_SECRET:?...}` aborta `docker compose` si falta, y `@Validated @ConfigurationProperties` valida longitud mínima. Las autoridades se releen de BD en cada request (evita rol *stale* en el token). `data.sql` se sustituyó por `DemoDataInitializer` en Java (el FK `owner_id` exige que los usuarios existan primero).

### Fase 7 — Problemas y errores encontrados (y cómo se resolvieron)

| Problema | Causa raíz | Solución |
|----------|-----------|----------|
| `git` no reconocido en PowerShell | Git no instalado / no en PATH | Instalar *Git for Windows*, reiniciar terminal, `git config` de identidad |
| `mvn` no reconocido | Maven no instalado; `winget install Apache.Maven` no encontró el paquete | Ejecutar Maven en **contenedor efímero**: `docker run --rm -v "${PWD}:/app" -w /app maven:3.9-eclipse-temurin-21 mvn verify` (documentado como decisión DevOps) |
| Repo sin inicializar tras generar mucho código | No se corrió `git init` al inicio | "Gitflow de emergencia": `git init` → commit inicial → ramas `main`, `develop`, `feature/*` |
| `Failed to load ApplicationContext` (todos los tests de integración caen) | `WebRoutingConfiguration` usaba `**` en posición **intermedia** de la ruta; `PathPatternParser` de Spring Boot 3 solo permite `**` como último elemento → `PatternParseException` al construir el bean. Habría roto también `docker compose up`, no solo los tests | Reemplazar los *view controllers* por `PathResourceResolver` + `SpaEntryPointResolver` con patrón `/**`; se eliminó la regex frágil de exclusión. Se añadió además la dependencia `spring-boot-starter-actuator` que faltaba |
| JaCoCo: cobertura `0.78 < 0.80`, `BUILD FAILURE` | Las ~40 clases nuevas de seguridad bajaron la cobertura | Claude **rehusó bajar el umbral** (queda en el commit y es *red flag*) y escribió tests hasta pasar de 56 a 84 (`AdminApiIntegrationTest`, `ActivityControllerIntegrationTest`, `DemoDataInitializerTest`). Al hacerlo detectó un bug real: `@LastModifiedBy` llegaba `null` porque el flush ocurre al cerrar la transacción → corregido con `saveAndFlush` antes de mapear |
| Test `deletesActivity` falla (la actividad "borrada" sigue apareciendo) | **Bug de producción**, no de test: `cascade = CascadeType.ALL` + `orphanRemoval` con el padre cargado en el contexto → Hibernate re-persistía la actividad ("deleted object would be re-saved by cascade"). Con PostgreSQL habría pasado igual | Borrar la actividad **a través del padre** (`owningProject.removeActivity(activity)`) para que `orphanRemoval` emita el DELETE; un solo mecanismo en vez de dos compitiendo |
| Correcciones preventivas de compilación | `Math.clamp` (resolución de sobrecarga ambigua) y `LazyInitializationException` en `DemoDataInitializerTest` (acceso a `owner` LAZY fuera de transacción) | `Math.min/Math.max`; `owner` añadido al `@EntityGraph` y `@Transactional` en el test; de paso se eliminó una query N+1 |
| `FATAL: password authentication failed for user "evmtracker"` al levantar Docker | Volumen de PostgreSQL de un intento anterior con contraseña distinta ("directory appears to contain a database; skipping initialization") | `docker compose down -v` para borrar el volumen y `docker compose up --build` para reinicializar limpio con el `.env` |

**Resultado de esta fase:** `BUILD SUCCESS`, **99 tests en verde**, JaCoCo por encima del 80 %, y `docker compose up --build` levantando PostgreSQL + app unificada, con `admin`/`gestor` y datos demo sembrados.

### Fase 8 — Refinamiento funcional y de UI/UX

Con la app en marcha se iteró sobre experiencia y reglas de negocio:

- **Datos demo y navegación:** `DemoDataInitializer` con 5 proyectos y 10 actividades; se aclaró que los valores numéricos (BAC, AC, %) se cargan en la **vista de detalle** al crear actividades, no al crear el proyecto.
- **Nueva regla de negocio (colaboración):** un `GESTOR` puede **ver en solo lectura** un proyecto ajeno si tiene al menos una **actividad asignada**, viendo únicamente sus tareas y pudiendo editar solo esas.
- **Dashboard:** tarjetas de métricas, gráficas, gráfica de portafolio interactiva (clic → filtra en la vista de proyectos), ancho adaptable coherente entre vistas y colores con más viveza.
- **Layout:** sidebar colapsable, submenús rediseñados, eliminación del header redundante y botón de cerrar sesión al pie junto al usuario.
- **Tablas:** filtros por nombre/responsable/usuario/acción, ordenamiento minimalista por columna según tipo de dato, y transformación responsiva a **tarjetas/acordeón** en pantallas pequeñas.
- **Localización:** datos y fechas en español con zona horaria de **Colombia (Bogotá)** en lugar de UTC.
- **Tooltips EVM:** info concisa (solo el nombre completo) sobre BAC, PV, EV, AC, etc.
- **Seguridad/UX del login:** el error `401` deja de mostrar el mensaje técnico y muestra *"Credenciales incorrectas…"*; se eliminó el texto que revelaba el uso del `.env` (*hardening*).

---

## 3. Prompts Clave

A continuación, los prompts más relevantes que guiaron a la IA, en orden cronológico. Se transcriben tal cual se usaron.

**Prompt 1 — Inicialización del skeleton y arquitectura (a Claude Code, con `/superpowers`)**

```text
Rol y Contexto: Actúa como un Arquitecto de Software Principal y experto en Clean Code.
Vamos a inicializar el esqueleto de una aplicación Fullstack para una prueba técnica crítica.
El sistema calculará indicadores de Valor Ganado (EVM).

Nombre del Proyecto y Estructura: El proyecto se llamará evm-tracker con /evm-tracker-api (Backend) y /evm-tracker-ui (Frontend).

Stack: Backend Java + Spring Boot 3.x (Web, Data JPA, PostgreSQL Driver, Lombok, OpenAPI/Swagger).
Frontend Angular 17+ con PrimeNG. Infraestructura Docker (contenedor único multi-stage + PostgreSQL).

Reglas de Calidad: UpperCamelCase para Clases/DTOs/Entidades; camelCase para variables/métodos;
nombres descriptivos en inglés; comentarios cortos que expliquen el "por qué"; sin números/strings
mágicos; la lógica de negocio no vive en los controladores, solo en @Service.

Genera solo el "Skeleton": árbol de directorios, Dockerfile multi-stage (build UI → build API copiando
dist/ a resources/static → run con JRE Alpine), docker-compose.yml (app-service en 8080 + postgres-db) y
application.yml conectado a PostgreSQL. No escribas la lógica EVM aún.
```

**Prompt 2 — Modelo de datos (entidades, repositorios y DTOs)**

```text
Contexto: La infraestructura base de evm-tracker-api ya está lista. Implementa la capa de Dominio
(Entidades JPA), Acceso a Datos (Repositorios) y DTOs para el MVP.

Reglas: UpperCamelCase/camelCase; Lombok (@Data en DTOs); usa BigDecimal en lugar de Double/Float
para moneda y porcentajes; los DTOs deben incluir validaciones (@NotBlank, @NotNull, @Min(0)).

Entidad Project: id, name, description, createdAt; OneToMany a Activity con CascadeType.ALL.
Entidad Activity: id, name, createdAt; ManyToOne a Project; budgetAtCompletion (BAC),
plannedProgressPercentage, actualProgressPercentage, actualCost (AC), todos BigDecimal.

Genera: Project.java, Activity.java, ProjectRepository, ActivityRepository, y los DTOs Request/Response.
```

**Prompt 3 — Lógica EVM y pruebas unitarias (JaCoCo 80 %)**

```text
Contexto: Rama feature/evm-calculations. Construye el core de EVM y sus pruebas unitarias para el 80% exigido.

Reglas: BigDecimal con RoundingMode.HALF_UP, escala 2. Fórmulas por Activity:
PV = (plannedProgress/100)*BAC; EV = (actualProgress/100)*BAC; CV = EV-AC; SV = EV-PV;
CPI = EV/AC (CASO BORDE: manejar AC=0/null); SPI = EV/PV (CASO BORDE: PV=0);
EAC = BAC/CPI (CASO BORDE: CPI=0); VAC = BAC-EAC.
Interpretaciones textuales para CPI y SPI (>1, <1, =1).

Genera: EvmMetricsDTO, ActivityEvmResponseDTO, ProjectEvmResponseDTO (con métricas consolidadas del
proyecto), EvmCalculationService (@Service puro, sin BD) y EvmCalculationServiceTest (JUnit 5, >80%
cobertura, casos borde explícitos). Clean Code, sin números mágicos.
```

> Decisiones cerradas dentro de este prompt (respondiendo a las preguntas de Claude): división por cero → `null` + `1.00` en el caso `0/0`; interpretaciones → `Enum` con código + etiqueta en español; JaCoCo → umbral que **rompe el build**.

**Prompt 4 — Capa REST, controladores y test de integración**

```text
Contexto: Las pruebas del servicio EVM pasaron. Implementa la capa CRUD, manejo de excepciones y
controladores REST documentados con OpenAPI.

Genera: GlobalExceptionHandler (@RestControllerAdvice, JSON estructurado sin stacktraces);
ProjectMapper/ActivityMapper; ProjectService/ActivityService (inyectan repos + EvmCalculationService,
CRUD, inyectan métricas en los Response DTOs); ProjectController/ActivityController
(/api/v1/projects, endpoints anidados de actividades, todos con @Operation/@ApiResponses/@Schema);
ProjectControllerIntegrationTest (@SpringBootTest + MockMvc). Inyección por constructor
(@RequiredArgsConstructor), lógica fuera de los controladores.
```

> Decisiones cerradas: H2 en memoria + perfil `test`; mappers manuales con `@Component`; incluir DELETE para completar el CRUD.

**Prompt 5 — Diagnóstico del `ApplicationContext` (depuración)**

```text
Contexto: Al ejecutar mvn verify, las pruebas de integración fallan porque el ApplicationContext de
Spring Boot no logra cargar (Failed to load ApplicationContext).
Tu tarea: analiza por qué falla la carga del contexto con el perfil de pruebas (application-test.yml y H2),
revisa ProjectControllerIntegrationTest, application-test.yml y el pom.xml, identifica la causa raíz exacta
y entrégame el código corregido para que el contexto levante y las pruebas pasen al 100%.
```

**Prompt 6 — Seguridad, RBAC, auditoría y variables desde `.env`**

```text
Contexto: App fullstack EVM-Tracker (Spring Boot 3, PostgreSQL, Angular 17 + PrimeNG). Implementa
seguridad (autenticación/autorización), RBAC y un nuevo layout con menú lateral, sin credenciales
quemadas en el código.

Backend: Spring Security + JWT; entidades User y Role (ADMIN, GESTOR); auditoría con
@EntityListeners(AuditingEntityListener) (createdBy/createdDate); visibilidad — ADMIN ve todo,
GESTOR solo lo suyo; credenciales por defecto leídas desde .env vía un DataInitializer;
endpoints de administración (crear usuarios, asignar roles, leer logs de trazabilidad).

Frontend: LoginComponent; MainLayout con sidebar por rol; rutas protegidas (/dashboard, /projects,
/admin/management, /admin/logs) con AuthGuard/RoleGuard; interceptor que adjunta el JWT.
Entrega también qué agregar al .env y al docker-compose.yml.
```

> Decisiones cerradas: `Role` con `ManyToOne`; `GESTOR` ve un proyecto solo si es *owner*; tabla `audit_logs` real con listener JPA; JWT en `localStorage`.

**Prompt 7 — Corrección de cobertura JaCoCo (sin bajar el umbral)**

```text
Contexto: mvn verify falló porque la cobertura quedó en 0.78 (78%) y el mínimo del pom.xml es 0.80.
Tu tarea: baja el umbral a 0.75 para que pase, O BIEN añade las pruebas unitarias faltantes si prefieres
mantener el 0.80. Verifica que el pom.xml quede listo para compilar en verde con mvn verify.
```

> Claude eligió **subir la cobertura** (56 → 84 tests) en lugar de bajar el umbral, y detectó de paso el bug de `@LastModifiedBy`.

**Prompt 8 — Regla de colaboración por actividad asignada**

```text
Contexto: Los gestores solo ven proyectos de los que son owners. Necesitamos flexibilizarlo:
si a un GESTOR se le asigna al menos una tarea en un proyecto que no es suyo, debe poder VER el proyecto
en solo lectura (sin editar ni eliminar el proyecto), viendo únicamente sus tareas asignadas y pudiendo
editar solo esas. Ajusta la capa de servicios/seguridad y las consultas de repositorio para reflejarlo.
```

**Prompt 9 — Rediseño de UI/UX (dashboard, layout, tablas)**

```text
Contexto: Rediseño integral del frontend (Angular + PrimeNG/PrimeFlex).
1. Dashboard: tarjetas de métricas + gráficas EVM.
2. Tooltips de ayuda en las siglas EVM (BAC, PV, EV, AC, CPI, SPI...).
3. Navegación: sidebar colapsable, submenús limpios, eliminar el header, mover "Cerrar sesión" al pie del
   sidebar junto al usuario.
4. Tablas (Proyectos, Usuarios, Trazabilidad): filtros por nombre/responsable/usuario/acción/entidad/fecha
   y ordenamiento asc/desc por columna.
5. Fechas y horas estrictamente en hora local de Colombia (Bogotá), no UTC.
```

**Prompt 10 — Login: mensaje de error amigable y hardening**

```text
Contexto: Mejora de seguridad y UX en el login.
1. Cuando las credenciales son incorrectas (401), captúralo en el AuthService/HttpInterceptor y muestra
   "Credenciales incorrectas. Por favor, verifica tu usuario y contraseña." en vez del mensaje técnico.
2. Elimina por completo el texto que menciona el archivo .env en la pantalla de login (no exponer detalles
   de despliegue). Ajusta el manejo de excepciones en el backend si es necesario.
```

**Prompts 11–12 — Retoques finales (colores, interactividad, responsive, tooltips concisos)**

```text
- Dashboard: ancho adaptable igual al resto de vistas; colores de tarjetas con más viveza (ni pálidos ni
  extremos); gráfica de comparativa interactiva (clic → detalle del proyecto).
- Detalle de proyecto: quitar botones superiores de "Actualizar"/"Nueva Actividad"; en la tabla de
  actividades, ordenamiento por columna y buscador por asignación.
- Responsive: en pantallas pequeñas las tablas se transforman en tarjetas/acordeón (dato principal visible,
  el resto se despliega al expandir).
- Tooltips EVM concisos: solo el nombre completo del concepto (p. ej. "BAC: Budget at Completion"),
  sin descripciones adicionales.
```

---

## 4. Resultado Final

Al terminar la conversación se llegó a una **aplicación fullstack EVM Tracker completa, verificada y desplegable en Docker**, con los tres entregables de Trycore encaminados.

**Backend (`evm-tracker-api`)** — Spring Boot 3.3.4 sobre Java 21 con arquitectura limpia por capas (entidad → repositorio → servicio → controlador). Lógica de EVM en un `@Service` puro con `BigDecimal`, política explícita y testeada de división por cero, y consolidación de proyecto por suma de valores nominales. Seguridad Spring Security + JWT con roles `ADMIN`/`GESTOR`, visibilidad por propiedad + asignación de tareas, y trazabilidad en tabla `audit_logs`. `GlobalExceptionHandler` con respuestas JSON limpias y documentación OpenAPI en `/swagger-ui.html`.

**Frontend (`evm-tracker-ui`)** — Angular 17 standalone + PrimeNG/PrimeFlex: login, layout con sidebar colapsable por rol, dashboard con tarjetas y gráficas, listado y detalle de proyectos (ruta hija), gestión de actividades, administración de usuarios y vista de trazabilidad. Filtros y ordenamiento en tablas, diseño responsivo a tarjetas, tooltips EVM, tags de estado de tres colores (verde/rojo/neutro para `null`), localización en español y zona horaria de Bogotá.

**Infraestructura** — `Dockerfile` multi-stage que compila Angular, lo inyecta en Spring Boot y empaqueta un `.jar` único; `docker-compose.yml` con el `app-service` (puerto 8080) y PostgreSQL 16 con healthcheck. Toda la configuración sensible por variables de entorno (`.env`), sin credenciales quemadas.

**Calidad verificada** — `mvn verify` en verde con **99 tests** pasando y cobertura JaCoCo **≥ 80 %** (umbral que rompe el build). Durante las pruebas se corrigieron dos bugs reales de producción: el enrutamiento SPA incompatible con `PathPatternParser` de Spring Boot 3 y el borrado de actividades que quedaba revertido por conflicto `cascade`/`orphanRemoval`. El stack completo levanta con `docker compose up --build`, sirviendo la UI y Swagger en `http://localhost:8080`, con usuarios `admin`/`gestor` y datos demo (5 proyectos, 10 actividades) sembrados al arranque.

**Entregables de la prueba** — Repositorio bajo Gitflow (`main`/`develop`/`feature/*`), este documento de proceso con los prompts textuales y las decisiones, y la base lista para grabar el video de máximo 10 minutos (dominio EVM → arquitectura → demo funcional → proceso con IA).

**Reflexión honesta** — Si se repitiera el ejercicio, se incorporarían desde el inicio pruebas E2E de frontend (Cypress/Playwright) para detectar antes los problemas de *overflow* en dropdowns y la adaptabilidad responsiva, y se centralizaría la estrategia de zonas horarias desde el primer día en lugar de ajustarla al final.
