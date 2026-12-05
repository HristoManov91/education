FROM eclipse-temurin:25-jdk-noble AS build
WORKDIR /src
COPY src/main/java/bg/hristomanov/education/aig/FixtureHttp.java src/main/java/bg/hristomanov/education/aig/Probe.java ./
RUN javac --release 25 -d /classes FixtureHttp.java Probe.java
FROM eclipse-temurin:25-jre-noble
WORKDIR /app
COPY --from=build --chown=10001:10001 /classes /app/classes
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java","-cp","/app/classes","bg.hristomanov.education.aig.FixtureHttp"]
