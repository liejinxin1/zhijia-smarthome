# 智家云 Java API：多阶段构建，运行时带 docker CLI 与 mosquitto_passwd（与 Python 版替身管理一致）
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends \
    curl mosquitto mosquitto-clients docker.io \
    && rm -rf /var/lib/apt/lists/*
COPY --from=build /build/target/zhijia-cloud-api-0.1.0.jar app.jar
ENV JAVA_OPTS=""
EXPOSE 8000
CMD ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]