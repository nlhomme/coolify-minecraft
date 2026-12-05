# Stage 1: build the plugin jar.
FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
COPY core core
COPY plugin plugin
RUN ./gradlew --no-daemon -q :plugin:jar

# Stage 2: the Paper server, with the plugin and the server config baked in.
FROM itzg/minecraft-server:java25
COPY --from=build /src/plugin/build/libs/CoolifyBridge.jar /plugins/CoolifyBridge.jar
COPY server/config/ /config/
ENTRYPOINT ["sh", "-c", "rm -f /data/eula.txt; exec /image/scripts/start"]
