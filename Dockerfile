#build
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q clean package -DskipTests

# chạy
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd -r -u 1001 chatnest
COPY --from=build /app/target/*.jar app.jar
USER chatnest
EXPOSE 8080
ENV SPRING_PROFILES_ACTIVE=prod
ENTRYPOINT ["java", "-jar", "app.jar"]
COPY --from=build /build/target/classes /app/classes
COPY start.sh /app/start.sh

# Chuyển định dạng xuống dòng Windows (CRLF) sang Linux (LF) & cấp quyền chạy
RUN sed -i 's/\r$//' /app/start.sh && chmod +x /app/start.sh

EXPOSE 10000
CMD ["/app/start.sh"]