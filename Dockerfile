# 1-bosqich: Loyihani build qilish (Maven + Java 17)
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY mvnw .
COPY .mvn .mvn
COPY src src
RUN mvn clean package -DskipTests

# 2-bosqich: Yengil runtime obrazda ishga tushirish
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/target/f1-telegram-bot-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
