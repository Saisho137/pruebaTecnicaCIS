---
name: arquitectura-limpia
description: Arquitectura limpia de service/ (módulos del scaffold, regla de dependencias hacia el centro, ArchUnit). Úsala al crear o mover una clase en service/, al tocar un pom.xml de módulo o la prueba ArchUnit, al auditar un cambio o PR contra la arquitectura, o al migrar código con estructura plana a los módulos.
---

# Arquitectura limpia del servicio

Los módulos, qué puede depender de qué y las reglas duras (dominio sin framework, CQRS, reactivo, dinero, fechas) están en `CLAUDE.md` §Arquitectura y en `docs/adr/0002-*` y `0003-*`; mandan sobre esta skill. Aquí está cómo se fuerza esa regla, dónde cae cada clase y cómo agregar, auditar o migrar sin romperla. Toda dependencia apunta **hacia el centro**: `model` es el centro, `usecase` lo rodea, los adaptadores y el entry point están afuera y `app-service` ensambla.

## Cómo se fuerza la regla

1. **Compilación.** El `pom.xml` de cada módulo declara solo las dependencias permitidas, así que una importación hacia afuera no compila. `domain/model` declara únicamente `reactor-core`.
2. **ArchUnit** en `app-service`: cubre lo que Maven no ve (paquetes de un mismo módulo, CQRS, ubicación de gateways y casos de uso, adaptadores que no se conocen entre sí).
3. **Revisión**: el agente `revisor-calidad` (reglas AR1–AR4) y la rama "Auditar" de esta skill.

Al escribir o cambiar un `pom.xml` de módulo o la prueba ArchUnit, lee [referencia.md](referencia.md) §1 y §2: trae las dependencias exactas por módulo, las reglas ArchUnit listas y sus dos trampas (jars del reactor y reglas vacías).

## Dónde va cada pieza

Paquete base `co.com.proteccion.cis.retiros` (abreviado `…`); agregado actual `simulacion`.

| Pieza                                                                                  | Módulo                | Paquete                       | Ejemplo                                                                          |
| -------------------------------------------------------------------------------------- | --------------------- | ----------------------------- | -------------------------------------------------------------------------------- |
| Entidad, value object (`record`), enum, política pura                                  | `domain/model`        | `….model.<agregado>`          | `Simulacion`, `Motivo`, `CodigoResultado`, `PoliticaRetiro`                      |
| Excepción de negocio                                                                   | `domain/model`        | `….model.<agregado>`          | `CalendarioNoDisponibleException`                                                |
| Gateway (interface con `Mono`/`Flux`)                                                  | `domain/model`        | `….model.<agregado>.gateways` | `SimulacionCommandGateway`, `CalendarioFestivosGateway`                          |
| Caso de uso, uno por acción                                                            | `domain/usecase`      | `….usecase.<accion>`          | `SimularRetiroUseCase`, `ConsultarSimulacionUseCase`                             |
| Controlador, DTO `record`, `@RestControllerAdvice`                                     | `reactive-web`        | `….api.<agregado>`, `….api`   | `SimulacionCommandController`, `SimularRetiroRequest`                            |
| `WebFilter` (id de solicitud, cabeceras, límite) y sus propiedades                     | `reactive-web`        | `….api.http`                  | `LimiteSolicitudesFilter`, `IdentificadorSolicitudFilter`                        |
| Adaptador R2DBC y su mapeo fila ↔ dominio                                              | `r2dbc-postgresql`    | `….r2dbc.<agregado>`          | `SimulacionCommandAdapter`, `SimulacionQueryAdapter`                             |
| Adaptador del calendario                                                               | `calendario-festivos` | `….calendario`                | `CalendarioFestivosCsvAdapter`                                                   |
| `main`, `@Bean` de casos de uso y `Clock`, `application.yml`, `db/migration`, ArchUnit | `app-service`         | `…`, `….config`               | `RetirosParcialesApplication`, `UseCasesConfig`, `V2__crea_tabla_simulacion.sql` |

- La clase `main` vive en el paquete base, para que el escaneo de componentes alcance `api`, `r2dbc` y `calendario`.
- Casos de uso y política son clases Java planas; `UseCasesConfig` las registra con `@Bean` explícito. Adaptadores y controladores sí llevan estereotipo de Spring (`@Repository`, `@Component`, `@RestController`).

## Nombres

Complementan la convención de `CLAUDE.md` §Convenciones de código:

- `<Accion><Agregado>UseCase`; `<Agregado>CommandGateway` / `<Agregado>QueryGateway`, y uno por dependencia externa (`CalendarioFestivosGateway`); el adaptador repite el nombre del gateway con `Adapter`; un controlador por lado: `<Agregado>CommandController` / `<Agregado>QueryController`.
- El objeto de dominio va sin sufijo (`Simulacion`). Los del borde llevan el suyo: `<Accion><Agregado>Request`, `<Agregado>Response` en `api`; filas o proyecciones privadas en el adaptador. Cada capa tiene su propio tipo y el mapeo vive en el borde que lo necesita.

## Rama: agregar una pieza

De adentro hacia afuera, con TDD (skill `pruebas-tdd`). Plantillas de código por capa en [referencia.md](referencia.md) §3: léelas antes del primer archivo de cada capa.

1. **Spec.** La regla que motiva la pieza existe en `spec/spec.md` con su `RN-xx` (si falta, skill `especificar-feature`). Terminado: tienes el `RN-xx` y el escenario Gherkin que la prueba va a cubrir.
2. **Modelo.** `record` inmutable o `enum` en `model.<agregado>`, con invariantes en el constructor compacto; el cálculo va en `PoliticaRetiro`. Terminado: cada tipo nuevo tiene prueba unitaria pura (sin Spring) que nombra su `RN-xx`.
3. **Gateway.** Interface en `model.<agregado>.gateways`, del lado que corresponda (comando escribe, consulta lee y devuelve `Mono.empty()` si no hay dato), con firmas que solo usan tipos del dominio, `Mono` y `Flux`. Terminado: cada método tiene un consumidor previsto en un caso de uso y ningún tipo de borde en su firma.
4. **Caso de uso.** Clase `final` en `usecase.<accion>`; recibe por constructor gateways, política y `Clock`; un método público reactivo que lee → aplica la política → persiste. Terminado: prueba con dobles de los gateways y `StepVerifier` por cada camino (éxito, cada código de rechazo, cada error).
5. **Adaptador.** Implementa el gateway en su módulo; SQL con `DatabaseClient` y `.bind`; cambios de esquema en una migración `V<n>__<descripcion>.sql` nueva en `app-service`. Una fuente bloqueante (archivo) se carga al arrancar o se aísla con `Schedulers.boundedElastic()` dentro del adaptador. Terminado: prueba con Testcontainers que escribe y lee contra PostgreSQL 16.
6. **Entry point.** Controlador que llama solo a casos de uso; DTO con Bean Validation según los límites de spec §3.1; códigos HTTP y envelope según la spec (§3.2–3.3). Terminado: prueba `WebTestClient` por cada código HTTP de la operación.
7. **Wiring y cierre.** `@Bean` del caso de uso en `UseCasesConfig`; un módulo nuevo entra al `<modules>` del padre y como dependencia de `app-service`; un paquete o tipo nuevo tiene su regla en la prueba ArchUnit. Terminado: `cd service && ./mvnw -B verify` en verde (skill `validacion-build`) y la tabla "Dónde va" describe cada clase nueva.

## Rama: auditar

Desde `service/`, sobre el diff (`git diff main...HEAD --name-only`) o el árbol completo. Cada hit es un hallazgo hasta que se demuestre lo contrario.

```bash
# Framework en el dominio
grep -rnE '^import (org\.springframework|jakarta|io\.r2dbc|com\.fasterxml|org\.slf4j|io\.swagger)' domain
# Dominio que conoce el exterior
grep -rnE 'retiros\.(api|r2dbc|calendario|config)[.;]' domain
# Inyección o transacciones en el dominio
grep -rnE '@(Component|Service|Autowired|Bean|Transactional)' domain
# Dependencia de más en un pom del dominio: solo reactor-core (+ reactive-streams) y model
./mvnw -q -pl domain/model,domain/usecase dependency:tree -Dscope=compile
# Adaptador que conoce otro adaptador o un caso de uso (repite con calendario-festivos y r2dbc)
grep -rnE 'retiros\.(usecase|api|calendario)[.;]' infrastructure/driven-adapters/r2dbc-postgresql
# Controlador que salta el caso de uso
grep -rnE '\.gateways\.|retiros\.r2dbc|DatabaseClient' infrastructure/entry-points
# Gateway fuera de model
grep -rlE 'interface [A-Za-z]+Gateway' domain/usecase infrastructure
# Consulta que escribe
grep -rlE 'QueryAdapter' infrastructure | xargs grep -nE 'INSERT|UPDATE|DELETE'
# Regla de negocio fuera del dominio (heurístico: revisa cada hit)
grep -rnE 'RoundingMode|CodigoResultado\.R0' infrastructure
# Colaborador creado a mano en un caso de uso
grep -rnE 'new [A-Za-z]+(Adapter|Gateway|UseCase)\(' domain
# Reloj sin inyectar
grep -rnE '(LocalDate|LocalDateTime|Instant)\.now\(' --include=*.java . | grep -v 'now(clock)'
# Bloqueo en la cadena reactiva
grep -rnE '\.block(First|Last)?\(|\.subscribe\(\)' --include=*.java . | grep '/src/main/'
```

Reporta `[BLOQUEANTE|IMPORTANTE|SUGERENCIA] archivo:línea — problema → corrección`. Romper la dirección de dependencias o CQRS es bloqueante; la corrección es mover la pieza al módulo correcto y la regla ArchUnit se mantiene intacta. Terminado: cada comando se ejecutó, cada hit tiene veredicto y la prueba ArchUnit está en verde.

## Rama: migrar estructura plana

Para el esqueleto de un solo módulo (`application/`, `domain/port`, `infrastructure/web|persistence`) o un PR abierto sobre esas rutas: lee [referencia.md](referencia.md) §4 antes de mover el primer archivo.
