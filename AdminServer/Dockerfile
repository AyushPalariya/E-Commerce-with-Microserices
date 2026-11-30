FROM eclipse-temurin:17-jdk
WORKDIR /app
COPY target/AdminServer-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8079
ENTRYPOINT ["java","-jar","app.jar"]