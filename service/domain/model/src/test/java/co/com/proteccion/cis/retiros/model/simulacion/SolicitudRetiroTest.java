package co.com.proteccion.cis.retiros.model.simulacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SolicitudRetiroTest {

    @Test
    @DisplayName("RN-12: la huella es un SHA-256 en hexadecimal")
    void huellaEsSha256() {
        assertThat(SolicitudesDePrueba.viviendaValida().construir().huella()).matches("[0-9a-f]{64}");
    }

    @Test
    @DisplayName("RN-12: montos con ceros a la derecha dan la misma huella (1000 = 1000.00)")
    void normalizaMontos() {
        var sinDecimales = SolicitudesDePrueba.viviendaValida()
                .conMonto("1000")
                .conEmbargos("0")
                .construir();
        var conDecimales = SolicitudesDePrueba.viviendaValida()
                .conMonto("1000.00")
                .conEmbargos("0.00")
                .construir();

        assertThat(sinDecimales.huella()).isEqualTo(conDecimales.huella());
    }

    @Test
    @DisplayName("RN-12: cualquier campo distinto cambia la huella")
    void distingueSolicitudes() {
        var base = SolicitudesDePrueba.viviendaValida();

        assertThat(base.construir().huella())
                .isNotEqualTo(SolicitudesDePrueba.viviendaValida()
                        .conMonto("1300001")
                        .construir()
                        .huella())
                .isNotEqualTo(SolicitudesDePrueba.viviendaValida()
                        .conMotivo("ED")
                        .construir()
                        .huella())
                .isNotEqualTo(SolicitudesDePrueba.viviendaValida()
                        .conFechaAfiliacion("2006-11-13")
                        .construir()
                        .huella());
    }

    @Test
    @DisplayName("La solicitud exige todos sus campos")
    void exigeCampos() {
        assertThatThrownBy(() -> new SolicitudRetiro(
                        LocalDate.parse("2025-02-08"),
                        null,
                        LocalDate.parse("2006-11-12"),
                        BigDecimal.ONE,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ONE))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("motivo");
    }
}
