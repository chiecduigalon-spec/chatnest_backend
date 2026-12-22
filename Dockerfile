# Giai đoạn 1: Build
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q clean package -DskipTests

# Giai đoạn 2: Chạy
FROM eclipse-temurin:17-jre
WORKDIR /app

COPY --from=build /app/target/*.jar /app/app.jar
COPY --from=build /app/target/classes /app/classes
COPY start.sh /app/start.sh

# Xử lý CRLF -> LF và cấp quyền chạy khi đang ở quyền root
RUN sed -i 's/\r$//' /app/start.sh && chmod +x /app/start.sh

# Tạo user thường để chạy an toàn sau khi đã cấp quyền xong
RUN useradd -r -u 1001 chatnest && chown -R chatnest:chatnest /app
USER chatnest

ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 10000
CMD ["/app/start.sh"]