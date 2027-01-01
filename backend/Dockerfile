FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q dependency:go-offline
COPY src src
RUN ./mvnw -q -DskipTests package && java -Djarmode=tools -jar target/*.jar extract --destination ext

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/ext/lib lib
COPY --from=build /app/ext/*.jar app.jar
# TieredStopAtLevel=1 et SerialGC : demarrage plus rapide quand le serveur se reveille
RUN printf '%s\n' -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -cp "/app/app.jar:$(ls /app/lib/*.jar | paste -sd: -)" > options
# Classes Java preparees a l'avance (CDS) : chaque reveil demande environ 40 % de calcul en moins.
# Demarrage a blanc sur une base vide en memoire, puis arret. En cas d'echec, le serveur demarre normalement sans cette archive.
RUN java -Xshare:dump > /dev/null 2>&1; \
    DB_URL='jdbc:h2:mem:cds;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH' DB_USER=sa DB_PASSWORD= \
    java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit=onRefresh @options ma.ensa.backend.BackendApplication > cds.log 2>&1; \
    ls -l app.jsa || tail -n 20 cds.log; rm -f cds.log
EXPOSE 80
ENTRYPOINT ["sh", "-c", "exec java -XX:SharedArchiveFile=/app/app.jsa -XX:MaxRAMPercentage=70 @/app/options -Dserver.port=${PORT:-80} ma.ensa.backend.BackendApplication"]
