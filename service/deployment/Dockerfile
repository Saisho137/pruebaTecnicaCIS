# syntax=docker/dockerfile:1

# Imagen del servicio en tres etapas:
#   build    JDK + wrapper de Maven (verifica el sha256 de Maven); empaqueta sin pruebas, que ya corre `verify` en el CI
#   capas    extrae el jar de Spring Boot en capas (dependencias aparte del código)
#   runtime  solo JRE, sin gestor de paquetes, sin root y con el código de solo lectura
# Bases fijadas por digest (Dependabot sube tag y digest juntos): una etiqueta movida no se cuela.
ARG JDK_IMAGE=eclipse-temurin:21.0.13.1_2-jdk-alpine@sha256:c07bb82e004a166b5d3d63b84ad70e2e822f228505e2e0c0b8dfdc2890d22f13
ARG JRE_IMAGE=eclipse-temurin:21.0.13.1_2-jre-alpine@sha256:5d7689f47d670aca766b9503a70bccc2d73b4eb9221ae8f714ae958313c4ce70

FROM ${JDK_IMAGE} AS build
SHELL ["/bin/ash", "-eo", "pipefail", "-c"]
# Contexto: la raíz del repo (ver Dockerfile.dockerignore). El calendario se lee de ../docs al empaquetar.
WORKDIR /build/service
COPY docs/festivos-colombia-2025-2027.csv /build/docs/
COPY service/ ./
# Si el CSV no entra al jar, el servicio no arranca: se verifica aquí y no en el despliegue.
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -q package -Dmaven.test.skip=true \
    && unzip -l infrastructure/driven-adapters/calendario-festivos/target/calendario-festivos-*.jar \
       | grep -q festivos-colombia-2025-2027.csv \
    && cp applications/app-service/target/app-service-*.jar /build/app.jar

FROM ${JRE_IMAGE} AS capas
WORKDIR /capas
COPY --from=build /build/app.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extraido

FROM ${JRE_IMAGE} AS runtime
# El servicio nunca instala paquetes: se quita apk. Usuario sin privilegios y sin shell de login.
RUN apk --purge del apk-tools \
    && addgroup -S -g 10001 retiros \
    && adduser -S -D -H -u 10001 -G retiros -s /sbin/nologin retiros
WORKDIR /app
# Las capas que menos cambian van primero. Dueño root: el proceso no puede modificar su propio código.
COPY --from=capas /capas/extraido/dependencies/ ./
COPY --from=capas /capas/extraido/spring-boot-loader/ ./
COPY --from=capas /capas/extraido/snapshot-dependencies/ ./
COPY --from=capas /capas/extraido/application/ ./
USER 10001:10001
ENV PORT=8080 \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
# Liveness de Actuator, el único endpoint de management expuesto, sin detalles.
HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
    CMD ["sh", "-c", "wget -qO- \"http://127.0.0.1:${PORT}/actuator/health/liveness\" > /dev/null || exit 1"]
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
