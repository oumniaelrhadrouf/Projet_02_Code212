FROM eclipse-temurin:17-jre

WORKDIR /app

COPY target/reservations-1.0.0.jar app.jar

ENV APP_BIND_ADDRESS=0.0.0.0

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]

CMD ["8080"]