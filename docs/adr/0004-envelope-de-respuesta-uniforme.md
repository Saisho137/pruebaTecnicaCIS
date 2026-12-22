# ADR-0004: Envelope de respuesta uniforme en lugar de ProblemDetail

- Estado: Aceptado
- Fecha: 2026-12-22

## Contexto

La spec preveía `ProblemDetail` (RFC 9457) para los errores y un cuerpo propio para las respuestas exitosas: dos formas distintas de respuesta. La persona dueña del servicio pide una estructura JSON genérica para todas las respuestas, con el código de negocio o técnico en un campo fijo, una descripción en lenguaje humano y el estado HTTP correcto, y el manejo de excepciones centralizado.

## Decisión

1. Toda respuesta (éxito o error) es `{codigo, descripcion, datos, errores}` con `Content-Type: application/json` (spec §3.2). `datos` es `null` en los errores; `errores` lista `{campo, mensaje}` solo en los 400 de validación.
2. El estado HTTP sigue la spec: 201 y 200 en éxito (incluidos R01–R04), 400, 404, 405, 406, 413, 415, 422, 429 y 500 en error (spec §3.3).
3. Un solo `@RestControllerAdvice` en `reactive-web` traduce las excepciones de los controladores. Un `WebExceptionHandler` de respaldo, con la misma fábrica de respuestas, cubre lo que no pasa por el advice: los errores de los filtros, como el límite de solicitudes. Las rutas inexistentes y el 405 los atiende el advice.
4. Lo verifica una prueba `WebTestClient` por fila de spec §3.3.

## Alternativas descartadas

- `ProblemDetail` (RFC 9457) para errores y un DTO propio para éxitos: es el estándar, pero deja dos formas de respuesta y el cliente busca el código en lugares distintos.
- `ProblemDetail` también en los éxitos: el RFC no está pensado para respuestas exitosas.

## Consecuencias

- El cliente siempre lee `codigo` y `descripcion` en el mismo lugar.
- Se pierde el `Content-Type` estándar `application/problem+json` y las herramientas que lo entienden.
- En los éxitos el envelope repite información que el estado HTTP ya da.
