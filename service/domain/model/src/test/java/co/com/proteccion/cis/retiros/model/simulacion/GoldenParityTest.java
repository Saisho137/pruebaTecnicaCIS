package co.com.proteccion.cis.retiros.model.simulacion;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Paridad contra los 200 casos dorados del legado (spec §7, ADR-0001). Ejercita la política directamente, sin Spring
 * ni base de datos. Un caso que difiere y no está en {@link #DESVIACIONES} hace fallar la prueba.
 */
@DisplayName("Paridad con el legado: 191 coincidencias + 9 desviaciones registradas (D-01, D-02)")
class GoldenParityTest {

    private static final Path GOLDEN = Path.of(System.getProperty("golden.csv"));
    private static final Path RESUMEN = Path.of(System.getProperty("paridad.resumen"));
    private static final int COINCIDENCIAS_ESPERADAS = 191;

    /** Desviaciones aprobadas por el panel (spec §7): casoId → resultado que debe dar el servicio. */
    private static final Map<String, Esperado> DESVIACIONES = Map.ofEntries(
            Map.entry("C024", Esperado.conFecha("D-01", "2026-05-04")),
            Map.entry("C030", Esperado.conFecha("D-01", "2026-06-30")),
            Map.entry("C080", Esperado.conFecha("D-01", "2026-11-03")),
            Map.entry("C109", Esperado.conFecha("D-01", "2025-07-01")),
            Map.entry("C115", Esperado.conFecha("D-01", "2026-06-30")),
            Map.entry("C034", Esperado.rechazoR03()),
            Map.entry("C061", Esperado.rechazoR03()),
            Map.entry("C170", Esperado.rechazoR03()),
            Map.entry("C188", Esperado.rechazoR03()));

    private static final List<String> COINCIDENCIAS = new ArrayList<>();
    private static final Map<String, String> DESVIACIONES_OBSERVADAS = new TreeMap<>();

    private final PoliticaRetiro politica = new PoliticaRetiro();

    static Stream<CasoGolden> casos() throws IOException {
        try (var lineas = Files.lines(GOLDEN, StandardCharsets.UTF_8)) {
            return lineas
                    .skip(1)
                    .map(linea -> linea.replace("\r", ""))
                    .filter(linea -> !linea.isBlank())
                    .map(CasoGolden::parse)
                    .toList()
                    .stream();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("casos")
    void reproduceElLegadoODesviaComoEstaRegistrado(CasoGolden caso) {
        var resultado = politica.evaluar(caso.solicitud(), CalendariosDePrueba.colombia2025a2027());
        var desviacion = DESVIACIONES.get(caso.id());
        var esperado = desviacion == null ? caso.legado() : desviacion.aplicarA(caso.legado());

        assertThat(resultado.codigo()).as(caso.id() + " código").isEqualTo(esperado.codigo());
        assertThat(resultado.montoAprobado()).as(caso.id() + " monto").isEqualByComparingTo(esperado.monto());
        assertThat(resultado.fechaValoracion()).as(caso.id() + " fecha").isEqualTo(esperado.fecha());

        if (desviacion == null) {
            COINCIDENCIAS.add(caso.id());
        } else {
            DESVIACIONES_OBSERVADAS.put(caso.id(), desviacion.id());
        }
    }

    @AfterAll
    static void verificaTotalesYEscribeResumen() throws IOException {
        assertThat(COINCIDENCIAS).hasSize(COINCIDENCIAS_ESPERADAS);
        assertThat(DESVIACIONES_OBSERVADAS.keySet()).containsExactlyInAnyOrderElementsOf(DESVIACIONES.keySet());
        Files.createDirectories(RESUMEN.getParent());
        Files.writeString(
                RESUMEN,
                "casos=%d%ncoincidencias=%d%ndesviaciones=%d%ndetalle=%s%n"
                        .formatted(
                                COINCIDENCIAS.size() + DESVIACIONES_OBSERVADAS.size(),
                                COINCIDENCIAS.size(),
                                DESVIACIONES_OBSERVADAS.size(),
                                DESVIACIONES_OBSERVADAS),
                StandardCharsets.UTF_8);
    }

    record Resultado(CodigoResultado codigo, BigDecimal monto, LocalDate fecha) {}

    /** Cómo cambia el resultado del legado en un caso con desviación registrada. */
    record Esperado(String id, CodigoResultado codigo, LocalDate fecha) {

        static Esperado conFecha(String id, String fecha) {
            return new Esperado(id, null, LocalDate.parse(fecha));
        }

        static Esperado rechazoR03() {
            return new Esperado("D-02", CodigoResultado.R03, null);
        }

        Resultado aplicarA(Resultado legado) {
            return codigo == null
                    ? new Resultado(legado.codigo(), legado.monto(), fecha)
                    : new Resultado(codigo, BigDecimal.ZERO, null);
        }
    }

    record CasoGolden(String id, SolicitudRetiro solicitud, Resultado legado) {

        static CasoGolden parse(String linea) {
            var c = linea.split(",", -1);
            var solicitud = new SolicitudRetiro(
                    LocalDate.parse(c[1]),
                    c[2],
                    LocalDate.parse(c[3]),
                    new BigDecimal(c[4]),
                    new BigDecimal(c[5]),
                    new BigDecimal(c[6]),
                    new BigDecimal(c[7]));
            // C-07: el legado graba 0001-01-01 en los rechazos; el golden lo trae vacío y el servicio responde null.
            var fecha = c[10].isEmpty() ? null : LocalDate.parse(c[10]);
            return new CasoGolden(
                    c[0], solicitud, new Resultado(CodigoResultado.valueOf(c[8]), new BigDecimal(c[9]), fecha));
        }

        @Override
        public String toString() {
            return id;
        }
    }
}
