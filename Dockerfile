# Immagine unica di Orbita: il backend Spring Boot serve anche il frontend Angular compilato.
# Build:  docker build -t orbita .
# Avvio:  vedi docker-compose.yml (profilo "app") o deploy/render.md

# 1. Frontend: build di produzione di Angular
FROM node:22-alpine AS frontend
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npx ng build --configuration production

# 2. Backend: jar con il frontend dentro classpath:/static
FROM eclipse-temurin:21-jdk AS backend
WORKDIR /app
COPY backend/mvnw backend/pom.xml ./
COPY backend/.mvn .mvn
RUN chmod +x mvnw && ./mvnw -B -ntp -q dependency:go-offline || true
COPY backend/config config
COPY backend/src src
COPY --from=frontend /app/dist/frontend/browser/ src/main/resources/static/
# Test, Checkstyle e formattazione girano gia' nella CI: qui si compila e basta.
RUN ./mvnw -B -ntp package -DskipTests -Dcheckstyle.skip=true -Dspotless.check.skip=true -Djacoco.skip=true \
    && cp target/orbita-backend-*.jar app.jar

# 3. Runtime: solo JRE, utente senza privilegi
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 orbita && mkdir -p /data/media && chown -R orbita /data
COPY --from=backend /app/app.jar app.jar
COPY deploy/docker-entrypoint.sh /usr/local/bin/docker-entrypoint.sh
RUN chmod +x /usr/local/bin/docker-entrypoint.sh
USER orbita
# Memoria tarata sul piano free di Render (512 MB): heap al 35% del container, il resto serve a
# metaspace, codice compilato e thread. Sotto carico il processo resta intorno a 450 MB. Con piu' RAM
# l'heap cresce in proporzione; i thread di Tomcat si alzano con SERVER_TOMCAT_THREADS_MAX.
ENV ORBITA_MEDIA_DIR=/data/media \
    MALLOC_ARENA_MAX=2 \
    SERVER_TOMCAT_THREADS_MAX=40 \
    JAVA_OPTS="-XX:MaxRAMPercentage=35 -XX:MaxMetaspaceSize=160m -XX:ReservedCodeCacheSize=48m -XX:TieredStopAtLevel=1 -Xss512k -XX:+UseSerialGC -Djdk.nio.maxCachedBufferSize=65536 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["/usr/local/bin/docker-entrypoint.sh"]
