package co.com.proteccion.cis.retiros.usecase.simularretiro;

import co.com.proteccion.cis.retiros.model.simulacion.Simulacion;

/** Resultado del comando: la simulación y si es la repetición de una ya guardada con la misma clave (RN-12). */
public record SimulacionRegistrada(Simulacion simulacion, boolean repetida) {

    static SimulacionRegistrada nueva(Simulacion simulacion) {
        return new SimulacionRegistrada(simulacion, false);
    }

    static SimulacionRegistrada repeticion(Simulacion simulacion) {
        return new SimulacionRegistrada(simulacion, true);
    }
}
