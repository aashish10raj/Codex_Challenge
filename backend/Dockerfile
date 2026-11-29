FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN mvn -B -ntp -DskipTests package

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S bankguard && adduser -S -G bankguard bankguard
WORKDIR /app
COPY --from=build --chown=bankguard:bankguard /build/target/bankguard-*.jar /app/bankguard.jar
USER bankguard
ENV PORT=8080 \
    JAVA_TOOL_OPTIONS="-Xms32m -Xmx224m -XX:MaxMetaspaceSize=128m -XX:ReservedCodeCacheSize=32m -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/bankguard.jar"]
