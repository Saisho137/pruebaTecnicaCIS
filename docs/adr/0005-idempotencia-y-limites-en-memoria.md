# ADR-0005: Idempotencia del comando y límites de solicitudes en memoria

- Estado: Aceptado
- Fecha: 2026-12-22

## Contexto

ADR-0003 aceptó que el `POST` no fuera idempotente porque una simulación no tiene efectos financieros. Aun así, un reintento por timeout o un doble clic crean simulaciones duplicadas, y un cliente sin límite puede saturar el servicio. Se toman prácticas de otra prueba técnica de la misma persona (pagos con tarjeta), proporcionadas a un servicio sin cobros ni llamadas salientes.

## Decisión

1. Header `Idempotency-Key` opcional (UUID) en el `POST` (spec RN-12):
   - La tabla `simulacion` guarda `clave_idempotencia` (`UNIQUE`, nullable). La huella (SHA-256 de la solicitud normalizada, calculada en el dominio) no se guarda: se recalcula de la solicitud guardada, que se persiste completa y sin pérdida (montos `numeric` con la escala del DDS, motivo tal como llega).
   - El caso de uso busca la clave en el lado del comando: misma huella → devuelve la simulación guardada (`Idempotent-Replayed: true`); otra huella → 422 `CLAVE_IDEMPOTENCIA_REUTILIZADA`.
   - Si dos solicitudes compiten, el adaptador convierte la violación del `UNIQUE` en una excepción de dominio y el caso de uso relee la ganadora.
2. Límite de solicitudes por IP de la conexión en un `WebFilter` de `reactive-web`: ventana fija, store acotado (Caffeine con máximo de clientes rastreados y expiración por ventana), 429 `LIMITE_SOLICITUDES_EXCEDIDO` con `Retry-After`. Límites por configuración validada al arrancar; solo las sondas `/actuator/health/liveness` y `/readiness` quedan fuera; `/actuator/health` cuenta porque consulta la base (enmienda tras la revisión de seguridad de R3).
3. Endurecimiento HTTP en `reactive-web`: `X-Request-Id` (reutilizado si cumple `^[\w-]{8,64}$`, si no UUID nuevo), `Cache-Control: no-store`, `nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, CSP `default-src 'none'` salvo Swagger, y cuerpo máximo de 16 KB.

## Alternativas descartadas

- Reclamo de la clave en memoria además del `UNIQUE` (como en la prueba de pagos): allí evita un segundo cobro en curso; aquí no hay cobro y el `UNIQUE` basta, también con varias instancias.
- Clave obligatoria: rompe a los clientes que no la envían, con poco beneficio en una simulación.
- Redis o Bucket4j para los límites: más infraestructura o dependencias para un solo proceso.
- Usar `X-Forwarded-For` como clave del límite: el cliente lo controla; solo se usaría detrás de un proxy de confianza configurado.

## Consecuencias

- Los reintentos con la misma clave no duplican simulaciones, incluso tras un reinicio.
- Los límites en memoria se reinician al arrancar y son por instancia; en producción se reemplazan por un WAF o un API gateway.
- El gateway de comando suma un método de lectura (`buscarPorClaveIdempotencia`) que solo usa el lado del comando.
