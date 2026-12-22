package co.com.proteccion.cis.retiros.model.simulacion;

/** Códigos de resultado de una simulación (spec §5). R99 no es un resultado: es la consulta sin simulación. */
public enum CodigoResultado {
    A00("Aprobado por el valor solicitado"),
    A01("Aprobado por un valor menor"),
    R01("Motivo no válido"),
    R02("No cumple antigüedad"),
    R03("Sin saldo disponible"),
    R04("Monto inválido");

    private final String descripcion;

    CodigoResultado(String descripcion) {
        this.descripcion = descripcion;
    }

    public String descripcion() {
        return descripcion;
    }
}
