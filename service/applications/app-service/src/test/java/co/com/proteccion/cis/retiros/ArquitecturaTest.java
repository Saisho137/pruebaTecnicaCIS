package co.com.proteccion.cis.retiros;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Regla de dependencias de ADR-0002 (sustituye al validateStructure del plugin). Importa sin {@code
 * DoNotIncludeJars}: en el reactor los módulos hermanos llegan como jars y la prueba pasaría en vacío.
 */
@AnalyzeClasses(packages = ArquitecturaTest.BASE, importOptions = ImportOption.DoNotIncludeTests.class)
class ArquitecturaTest {

    static final String BASE = "co.com.proteccion.cis.retiros";
    private static final String MODEL = BASE + ".model..";
    private static final String USECASE = BASE + ".usecase..";
    private static final String API = BASE + ".api..";
    private static final String R2DBC = BASE + ".r2dbc..";
    private static final String CALENDARIO = BASE + ".calendario..";
    private static final String GATEWAYS = BASE + ".model..gateways..";

    @ArchTest
    static final ArchRule dominioSoloDependeDeJavaYReactor = classes()
            .that()
            .resideInAnyPackage(MODEL, USECASE)
            .should()
            .onlyDependOnClassesThat()
            .resideInAnyPackage("java..", "reactor..", "org.reactivestreams..", MODEL, USECASE);

    @ArchTest
    static final ArchRule modelNoConoceCasosDeUso = noClasses()
            .that()
            .resideInAPackage(MODEL)
            .should()
            .dependOnClassesThat()
            .resideInAPackage(USECASE);

    @ArchTest
    static final ArchRule adaptadoresSoloConocenElModelo = noClasses()
            .that()
            .resideInAnyPackage(R2DBC, CALENDARIO)
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(USECASE, API);

    @ArchTest
    static final ArchRule adaptadoresNoSeConocenEntreSi = noClasses()
            .that()
            .resideInAPackage(R2DBC)
            .should()
            .dependOnClassesThat()
            .resideInAPackage(CALENDARIO)
            .orShould()
            .dependOnClassesThat()
            .resideInAPackage(BASE + ".config..");

    @ArchTest
    static final ArchRule calendarioNoConoceR2dbc = noClasses()
            .that()
            .resideInAPackage(CALENDARIO)
            .should()
            .dependOnClassesThat()
            .resideInAPackage(R2DBC);

    @ArchTest
    static final ArchRule controladoresSoloHablanConCasosDeUso = noClasses()
            .that()
            .resideInAPackage(API)
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(GATEWAYS, R2DBC, CALENDARIO);

    @ArchTest
    static final ArchRule gatewaysSonInterfacesDelModelo = classes()
            .that()
            .haveSimpleNameEndingWith("Gateway")
            .should()
            .resideInAPackage(GATEWAYS)
            .andShould()
            .beInterfaces();

    @ArchTest
    static final ArchRule casosDeUsoEnSuModulo =
            classes().that().haveSimpleNameEndingWith("UseCase").should().resideInAPackage(USECASE);

    @ArchTest
    static final ArchRule consultasNoUsanComandos = noClasses()
            .that()
            .resideInAPackage(USECASE)
            .and()
            .haveSimpleNameStartingWith("Consultar")
            .should()
            .dependOnClassesThat()
            .haveSimpleNameEndingWith("CommandGateway");

    @ArchTest
    static final ArchRule adaptadoresDeConsultaNoEscriben = noClasses()
            .that()
            .haveSimpleNameEndingWith("QueryAdapter")
            .should()
            .dependOnClassesThat()
            .haveSimpleNameEndingWith("CommandGateway");
}
