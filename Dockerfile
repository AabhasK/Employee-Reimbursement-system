FROM maven:3-eclipse-temurin-21
WORKDIR /app
COPY pom.xml .
COPY src/ src/
RUN mvn -B -DskipTests compile exec:help
EXPOSE 8080
CMD ["mvn", "-B", "exec:exec"]
