package co.com.proteccion.cis.retiros.model.simulacion;

import java.util.UUID;

/** RN-01: la consulta no encuentra la simulación (404 R99). Solo lleva el id, nunca datos del afiliado. */
public class SimulacionNoEncontradaException extends RuntimeException {

    public SimulacionNoEncontradaException(UUID id) {
        super("Simulación no encontrada: " + id);
    }
}
