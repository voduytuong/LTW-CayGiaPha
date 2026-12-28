FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src/backend
COPY backend/pom.xml .
RUN mvn -B -q dependency:go-offline
COPY backend/src ./src
# pom.xml chép hợp đồng API từ ../docs/openapi vào tệp jar
COPY docs/openapi /src/docs/openapi
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:17-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl mysql-client \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /src/backend/target/giapha-backend.jar app.jar
COPY db/migration ./db/migration
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
