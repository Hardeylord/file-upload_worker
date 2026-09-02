FROM eclipse-temurin:21-jdk-alpine AS dependencies
RUN apk add --no-cache maven
WORKDIR /builder
COPY pom.xml .
RUN mvn dependency:go-offline

FROM dependencies AS builder
COPY src ./src
RUN mvn clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine AS runtime
RUN apk add --no-cache ffmpeg
WORKDIR /transcoding
COPY --from=builder /builder/target/*.jar transcoding.jar

CMD ["java", "-jar", "transcoding.jar"]