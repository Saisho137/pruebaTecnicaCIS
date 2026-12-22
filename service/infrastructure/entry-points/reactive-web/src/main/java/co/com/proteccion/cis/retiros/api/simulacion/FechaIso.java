package co.com.proteccion.cis.retiros.api.simulacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Fecha dentro del rango del tipo DDS {@code L} con formato {@code *ISO}: 0001-01-01 a 9999-12-31 (spec §3.1). */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = FechaIsoValidator.class)
public @interface FechaIso {

    String message() default "debe estar entre 0001-01-01 y 9999-12-31";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
