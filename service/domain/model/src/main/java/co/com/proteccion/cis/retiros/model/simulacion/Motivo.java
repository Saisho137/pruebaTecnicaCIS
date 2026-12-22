package co.com.proteccion.cis.retiros.model.simulacion;

import java.util.Arrays;
import java.util.Optional;

/** Motivos de retiro aceptados (RN-03). Calamidad (CA) no se migra: es R01 (C-06, DT-03). */
public enum Motivo {
    VI,
    ED;

    /** El motivo llega como texto: uno desconocido no es un error de entrada sino un R01. */
    public static Optional<Motivo> desde(String codigo) {
        return Arrays.stream(values()).filter(m -> m.name().equals(codigo)).findFirst();
    }
}
