# Diagnóstico de una prueba roja o intermitente

Lee esto cuando una prueba falla sin que lo esperes (no el rojo buscado del paso 2) o pasa unas veces sí y otras no. La pregunta es quién tiene la razón: la prueba o el código. Una prueba que atrapó un defecto real está haciendo su trabajo.

## Paso 1. Reproducir en aislamiento

Desde `service/`:

```bash
./mvnw -B -pl <módulo> -am test -Dtest='<Clase>Test#<metodo>' -Dsurefire.failIfNoSpecifiedTests=false
```

Lee `<módulo>/target/surefire-reports/<paquete>.<Clase>Test.txt` (mensaje y traza) y, si hace falta más detalle, `TEST-<paquete>.<Clase>Test.xml` del mismo directorio. Si no se reproduce sola pero falla en la suite, salta al paso 4.

Terminado cuando: tienes el mensaje de fallo completo y sabes si se reproduce sola, solo en la suite, o de forma intermitente.

## Paso 2. Clasificar

| Clase    | Señales                                                                                                        | Qué se cambia                                                                                         |
| -------- | -------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------- |
| Entorno  | Ver tabla de abajo: Docker, imagen, red. Falla antes de ejecutar la lógica.                                    | El entorno. Ni la prueba ni el código                                                                 |
| Código   | La prueba afirma lo que dice la spec y el diff reciente cambió esa lógica.                                     | El código de producción. La prueba se queda como está                                                 |
| Prueba   | Esperado distinto a la spec, fixture desactualizado, doble que ya no refleja el contrato del gateway.          | La prueba, alineándola con la spec                                                                    |
| Contrato | El comportamiento cambió a propósito (decisión del panel, nueva regla) y la prueba describe el contrato viejo. | Primero la spec (skill `especificar-feature`), luego la prueba. Si la intención no es clara, pregunta |

Compara contra `git diff` y contra la regla `RN-xx` que nombra la prueba. Si la evidencia no alcanza para decidir entre "código" y "prueba", preséntala y pregunta.

Terminado cuando: el fallo tiene una sola clase, con la evidencia (línea del diff, regla de la spec o síntoma de entorno) que la sostiene.

## Paso 3. Arreglar la causa

Aplica el cambio mínimo en lo que indicó la clase, corre la prueba sola y luego el módulo (`./mvnw -B -pl <módulo> -am test`). Una prueba roja de paridad sigue la skill `paridad-golden`.

Terminado cuando: la prueba y el módulo están verdes, la aserción original sigue igual de estricta (o más) y puedes explicar el fallo en 2–3 líneas: qué estaba mal, por qué fallaba y qué cambiaste.

## Paso 4. Intermitentes

Repite para confirmar la intermitencia:

```bash
for i in $(seq 1 10); do ./mvnw -B -q -pl <módulo> -am test -Dtest='<Clase>Test' -Dsurefire.failIfNoSpecifiedTests=false || echo "falló en la corrida $i"; done
```

Causas, de la más a la menos frecuente en este servicio:

- Hora del sistema: algo usa el reloj real. Inyecta `Clock.fixed(...)`.
- Estado compartido: filas que otra prueba dejó en el contenedor PostgreSQL, campos estáticos mutables. Cada prueba crea sus datos con ids propios y no depende de conteos globales de la tabla.
- Esperas con tiempo real en cadenas reactivas: `StepVerifier.withVirtualTime`.
- Datos aleatorios que a veces caen en un borde: fija el valor, y si el borde importa, dale su propia prueba.

Terminado cuando: 10 corridas seguidas pasan y la causa quedó corregida, no reintentada.

## Síntomas de entorno

| Síntoma                                                                                           | Comprobación y salida                                                                                                                        |
| ------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------- |
| Testcontainers no encuentra Docker (mensaje del tipo "Could not find a valid Docker environment") | `docker info` debe responder. Arranca Docker Desktop o Colima; con un socket no estándar, configura Testcontainers según su documentación    |
| No descarga la imagen de PostgreSQL                                                               | `docker pull` de la imagen que usa la prueba: red, proxy o límite del registro. No es un defecto del código                                  |
| El contenedor arranca pero falla la migración Flyway                                              | Es un defecto real del SQL de migración: clase "código"                                                                                      |
| La prueba usa la base de `docker compose` en vez del contenedor                                   | Falta enlazar las propiedades R2DBC/Flyway al contenedor (`@ServiceConnection` o `@DynamicPropertySource`): clase "prueba"                   |
| Falla solo en el CI                                                                               | Compara versión de Java, `TZ` y locale con el entorno local; una dependencia de la zona horaria por defecto es un `Clock` sin zona explícita |
| Rojo en `domain/*` por Spring, R2DBC o Jakarta en el classpath                                    | El dominio importó infraestructura: clase "código", lo confirma la prueba ArchUnit                                                           |
