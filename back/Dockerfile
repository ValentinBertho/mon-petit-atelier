FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN apk add --no-cache maven && mvn clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
# Mémoire : Railway facture la mémoire réellement occupée, et le conteneur y voit 32 Go.
# Sans plafond, la JVM s'autorise 8 Go de tas (25 % de la RAM vue), le laisse grossir et ne le
# rend jamais : ~0,7 Go occupé en continu. Plafonds absolus ; le ramasse-miettes série est le
# plus économe pour un petit tas, et MALLOC_ARENA_MAX limite la mémoire native.
# Réglable sans recompiler : poser JAVA_OPTS dans les variables Railway (remplace la valeur).
ENV MALLOC_ARENA_MAX=2 \
    JAVA_OPTS="-Xms128m -Xmx512m -XX:MaxMetaspaceSize=256m -XX:ReservedCodeCacheSize=64m -Xss512k -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError"

EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
