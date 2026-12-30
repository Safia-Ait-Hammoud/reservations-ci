# À construire après : mvn clean verify
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY target/lib/ lib/
COPY target/reservations-1.0.0.jar app.jar
USER 10001
ENV APP_HOST=0.0.0.0
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar", "8080"]
