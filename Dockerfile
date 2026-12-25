FROM node:24-alpine AS frontend
WORKDIR /app
COPY package*.json tsconfig.json ./
RUN npm ci --ignore-scripts --no-audit --no-fund
COPY frontend frontend
RUN npm run build

FROM maven:3.9-eclipse-temurin-17 AS backend
WORKDIR /app
COPY pom.xml .
COPY src src
COPY --from=frontend /app/src/main/resources/static/app.js src/main/resources/static/app.js
RUN mvn -B -ntp clean verify

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY --from=backend /app/target/tickets.jar .
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java","-jar","tickets.jar"]
