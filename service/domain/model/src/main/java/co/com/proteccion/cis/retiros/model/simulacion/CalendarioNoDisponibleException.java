package co.com.proteccion.cis.retiros.model.simulacion;

/** RN-09: valorar exige consultar una fecha fuera de la cobertura del calendario (422). Sin datos del afiliado. */
public class CalendarioNoDisponibleException extends RuntimeException {

    public CalendarioNoDisponibleException() {
        super("No hay calendario de festivos para valorar en la fecha solicitada");
    }
}
