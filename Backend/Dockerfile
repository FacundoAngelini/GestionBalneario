
FROM maven:3.9.9-amazoncorretto-21-debian-bookworm AS build
WORKDIR /app
# Tope de memoria para Maven (equipos con poca RAM)
ENV MAVEN_OPTS="-Xmx640m"
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn clean package -DskipTests


FROM eclipse-temurin:21-jdk-jammy
WORKDIR /app
RUN groupadd --system app && useradd --system --gid app --no-create-home app
COPY --from=build /app/target/*.jar app.jar
USER app
EXPOSE 8080
# Heap: hasta la mitad de la memoria del contenedor (mem_limit en docker-compose.yml)
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=50", "-jar", "app.jar"]
