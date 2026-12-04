FROM node:20-alpine AS webcheck
WORKDIR /web-check
COPY src/main/resources/web/app.js ./app.js
COPY src/main/resources/web/service-worker.js ./service-worker.js
RUN node --check app.js && node --check service-worker.js && touch /web-check/javascript-valid

FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src ./src
COPY --from=webcheck /web-check/javascript-valid /tmp/javascript-valid
RUN mvn --batch-mode --no-transfer-progress clean verify dependency:copy-dependencies -DoutputDirectory=target/dependency

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /workspace/target/ucc-smartroute-1.0.0.jar /app/ucc-smartroute.jar
COPY --from=build /workspace/target/dependency /app/lib
ENV PORT=8080
EXPOSE 8080
CMD ["java", "--add-modules", "jdk.httpserver", "-cp", "/app/ucc-smartroute.jar:/app/lib/*", "gh.ucc.smartroute.web.SmartRouteServer"]
