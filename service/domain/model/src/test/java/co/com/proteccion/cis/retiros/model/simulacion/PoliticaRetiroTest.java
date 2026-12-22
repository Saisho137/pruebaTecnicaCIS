package co.com.proteccion.cis.retiros.model.simulacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PoliticaRetiroTest {

    private final PoliticaRetiro politica = new PoliticaRetiro();
    private final CalendarioFestivos calendario = CalendariosDePrueba.colombia2025a2027();

    private ResultadoSimulacion evaluar(SolicitudesDePrueba solicitud) {
        return politica.evaluar(solicitud.construir(), calendario);
    }

    private static void esRechazo(ResultadoSimulacion resultado, CodigoResultado codigo) {
        assertThat(resultado.codigo()).isEqualTo(codigo);
        assertThat(resultado.montoAprobado()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(resultado.fechaValoracion()).isNull();
    }

    @Nested
    class MontoInvalido {

        @ParameterizedTest(name = "RN-02: monto {0} → R04")
        @ValueSource(strings = {"0", "-50000"})
        @DisplayName("RN-02: monto solicitado ≤ 0 → R04 con monto 0 y fecha nula (RN-10)")
        void rechazaConR04(String monto) {
            esRechazo(evaluar(SolicitudesDePrueba.viviendaValida().conMonto(monto)), CodigoResultado.R04);
        }

        @Test
        @DisplayName("RN-02: R04 se evalúa antes que el motivo (C065, C105)")
        void r04GanaAlMotivoInvalido() {
            esRechazo(evaluar(SolicitudesDePrueba.viviendaValida().conMonto("0").conMotivo("XX")), CodigoResultado.R04);
        }
    }

    @Nested
    class MotivoValido {

        @ParameterizedTest(name = "RN-03: motivo {0} → R01")
        @ValueSource(strings = {"CA", "XX", "SA", "VJ"})
        @DisplayName("RN-03: motivo distinto de VI y ED → R01")
        void rechazaConR01(String motivo) {
            esRechazo(evaluar(SolicitudesDePrueba.viviendaValida().conMotivo(motivo)), CodigoResultado.R01);
        }

        @Test
        @DisplayName("RN-03: R01 se evalúa antes que el saldo neto")
        void r01GanaAlSaldoNeto() {
            var solicitud = SolicitudesDePrueba.viviendaValida()
                    .conMotivo("CA")
                    .conSaldo("1000000.00")
                    .conEmbargos("1000000.00");
            esRechazo(evaluar(solicitud), CodigoResultado.R01);
        }

        @Test
        @DisplayName("RN-03/RN-09: un rechazo radicado el 2027-12-31 no consulta el calendario")
        void rechazoNoConsultaElCalendario() {
            esRechazo(
                    evaluar(SolicitudesDePrueba.viviendaValida().conMotivo("CA").conFechaRadicacion("2027-12-31")),
                    CodigoResultado.R01);
        }
    }

    @Nested
    class SaldoNeto {

        @ParameterizedTest(name = "RN-04: saldo {0} − embargos {1} ≤ 0 → R03")
        @CsvSource({"1000000.00, 1000000.00", "129823063.35, 214520042.24"})
        @DisplayName("RN-04: saldo neto ≤ 0 → R03, sin valor absoluto (D-02)")
        void rechazaConR03(String saldo, String embargos) {
            esRechazo(
                    evaluar(SolicitudesDePrueba.viviendaValida().conSaldo(saldo).conEmbargos(embargos)),
                    CodigoResultado.R03);
        }

        @Test
        @DisplayName("RN-04: R03 se evalúa antes que la antigüedad")
        void r03GanaALaAntiguedad() {
            var solicitud = SolicitudesDePrueba.viviendaValida()
                    .conSaldo("500.00")
                    .conEmbargos("500.00")
                    .conFechaAfiliacion("2025-01-01");
            esRechazo(evaluar(solicitud), CodigoResultado.R03);
        }
    }

    @Nested
    class MaximoYMontoAprobado {

        @Test
        @DisplayName("RN-08: aprobación total por vivienda → A00 por lo solicitado")
        void apruebaTotal() {
            var resultado = evaluar(SolicitudesDePrueba.viviendaValida());

            assertThat(resultado.codigo()).isEqualTo(CodigoResultado.A00);
            assertThat(resultado.montoAprobado()).isEqualByComparingTo("1300000");
            assertThat(resultado.fechaValoracion()).isEqualTo(LocalDate.parse("2025-02-08"));
        }

        @Test
        @DisplayName("RN-05: el máximo se trunca al peso, no se redondea (C-01) → A01")
        void truncaElMaximo() {
            var solicitud = SolicitudesDePrueba.viviendaValida()
                    .conFechaRadicacion("2025-09-24")
                    .conFechaAfiliacion("2009-03-28")
                    .conSaldo("150847591.79")
                    .conEmbargos("41071678.71")
                    .conMonto("107668404");

            var resultado = evaluar(solicitud);

            assertThat(resultado.codigo()).isEqualTo(CodigoResultado.A01);
            assertThat(resultado.montoAprobado()).isEqualByComparingTo("98798321");
        }

        @Test
        @DisplayName("RN-08: pedir exactamente el máximo → A00")
        void pedirElMaximoEsA00() {
            var solicitud = SolicitudesDePrueba.viviendaValida()
                    .conSaldo("1000.00")
                    .conEmbargos("0")
                    .conMonto("900");

            assertThat(evaluar(solicitud).codigo()).isEqualTo(CodigoResultado.A00);
        }
    }

    @Nested
    class Antiguedad {

        @Test
        @DisplayName("RN-06: vivienda con 5 meses de antigüedad → R02")
        void rechazaConR02() {
            var solicitud = SolicitudesDePrueba.viviendaValida()
                    .conFechaRadicacion("2025-10-02")
                    .conFechaAfiliacion("2025-05-09")
                    .conSaldo("98767226.79")
                    .conEmbargos("0")
                    .conMonto("98007304");
            esRechazo(evaluar(solicitud), CodigoResultado.R02);
        }

        @Test
        @DisplayName("RN-06: 12 meses calendario con menos de 365 días aprueban (C014, DT-01)")
        void doceMesesSinDiasAprueban() {
            var solicitud = SolicitudesDePrueba.viviendaValida()
                    .conFechaRadicacion("2026-10-17")
                    .conFechaAfiliacion("2025-10-18")
                    .conSaldo("103032869.42")
                    .conEmbargos("0")
                    .conMonto("5466000");

            assertThat(evaluar(solicitud).codigo()).isEqualTo(CodigoResultado.A00);
        }

        @ParameterizedTest(name = "RN-06: afiliación {0} → R02")
        @ValueSource(strings = {"2025-03-31", "2026-03-01"})
        @DisplayName("RN-06: 11 meses o afiliación posterior a la radicación → R02")
        void onceMesesOMesesNegativos(String afiliacion) {
            esRechazo(
                    evaluar(SolicitudesDePrueba.viviendaValida()
                            .conFechaRadicacion("2026-02-10")
                            .conFechaAfiliacion(afiliacion)),
                    CodigoResultado.R02);
        }

        @Test
        @DisplayName("RN-07: educación no exige antigüedad")
        void educacionSinAntiguedad() {
            var solicitud = SolicitudesDePrueba.educacionValida().conFechaAfiliacion("2025-11-01");

            assertThat(evaluar(solicitud).codigo()).isEqualTo(CodigoResultado.A01);
        }
    }

    @Nested
    class TopeEducacion {

        @Test
        @DisplayName("RN-07: educación topada por la matrícula → A01 por la matrícula")
        void topaPorMatricula() {
            var resultado = evaluar(SolicitudesDePrueba.educacionValida());

            assertThat(resultado.codigo()).isEqualTo(CodigoResultado.A01);
            assertThat(resultado.montoAprobado()).isEqualByComparingTo("9490000");
            assertThat(resultado.fechaValoracion()).isEqualTo(LocalDate.parse("2025-11-27"));
        }

        @Test
        @DisplayName("RN-07: matrícula mayor que el máximo → tope = máximo")
        void topaPorMaximo() {
            var solicitud = SolicitudesDePrueba.educacionValida()
                    .conSaldo("1000.00")
                    .conEmbargos("0")
                    .conMatricula("5000")
                    .conMonto("2000");

            assertThat(evaluar(solicitud).montoAprobado()).isEqualByComparingTo("900");
        }

        @Test
        @DisplayName("RN-07: educación con matrícula 0 → A01 por $0 (DT-04)")
        void matriculaCero() {
            var resultado = evaluar(SolicitudesDePrueba.educacionValida().conMatricula("0"));

            assertThat(resultado.codigo()).isEqualTo(CodigoResultado.A01);
            assertThat(resultado.montoAprobado()).isEqualByComparingTo(BigDecimal.ZERO);
        }
    }

    @Nested
    class FechaValoracion {

        @ParameterizedTest(name = "RN-09: radicada {0} → valora {1}")
        @CsvSource({
            "2025-02-25, 2025-02-25",
            "2025-02-26, 2025-02-27",
            "2026-04-30, 2026-05-04",
            "2025-12-31, 2026-01-02",
            "2025-05-03, 2025-05-03"
        })
        @DisplayName("RN-09: día ≤ 25 valora ese día; > 25, siguiente día hábil con festivos 2025+ (D-01)")
        void valora(LocalDate radicacion, LocalDate esperada) {
            var resultado = evaluar(SolicitudesDePrueba.viviendaValida().conFechaRadicacion(radicacion.toString()));

            assertThat(resultado.fechaValoracion()).isEqualTo(esperada);
        }

        @Test
        @DisplayName("RN-09: día ≤ 25 fuera de 2025–2027 valora ese día sin consultar el calendario")
        void diaDeCorteFueraDeCobertura() {
            var resultado = evaluar(SolicitudesDePrueba.viviendaValida().conFechaRadicacion("2028-03-10"));

            assertThat(resultado.fechaValoracion()).isEqualTo(LocalDate.parse("2028-03-10"));
        }

        @Test
        @DisplayName("RN-09: aprobación radicada el 2027-12-31 → CalendarioNoDisponibleException (422)")
        void sinCobertura() {
            var solicitud = SolicitudesDePrueba.viviendaValida().conFechaRadicacion("2027-12-31");

            assertThatThrownBy(() -> evaluar(solicitud)).isInstanceOf(CalendarioNoDisponibleException.class);
        }
    }
}
