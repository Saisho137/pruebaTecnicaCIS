## Qué

<!-- Qué cambia este PR. -->

## Por qué

<!-- Reto (R1–R4), regla RN-xx, desviación D-xx, deuda DT-xx o ADR relacionados. -->

## Cómo probarlo

<!-- Pasos para verificar el cambio: cURL, Swagger o prueba que lo cubre. -->

## Checklist

- [ ] `cd service && ./mvnw -B verify` pasa en local (si toca `service/`)
- [ ] La spec (`spec/spec.md`) y los ADR están al día; la regla nueva tiene su prueba que nombra la `RN-xx`
- [ ] La paridad sigue en 191/200 + 9 desviaciones registradas (o la diferencia nueva está en la spec §7)
- [ ] Sin secretos, sin PII ni montos del afiliado en logs y SQL solo con parámetros enlazados
- [ ] Sin `@Disabled`, sin `double` para dinero y sin `block()` en la cadena reactiva
- [ ] `AI_LOG.md` actualizado
