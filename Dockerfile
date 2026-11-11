# 테스트·커버리지 게이트는 CI(./gradlew build)가 담당하고, 이미지 빌드는 bootJar만 만든다.
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN ./gradlew --no-daemon dependencies > /dev/null
COPY src src
RUN ./gradlew --no-daemon bootJar \
    && cp "$(ls build/libs/*.jar | grep -v -- '-plain.jar')" app.jar

FROM eclipse-temurin:25-jre
WORKDIR /app
RUN groupadd --system app && useradd --system --gid app app \
    && mkdir -p /app/uploads && chown app:app /app/uploads
COPY --from=build /workspace/app.jar app.jar
USER app
ENV IMAGE_STORAGE_DIR=/app/uploads
# 시각은 zone 없는 LocalDateTime으로 저장·응답하므로 JVM 시간대가 KST여야 웹에 맞게 보인다(기본 UTC면 9시간 어긋남).
ENV TZ=Asia/Seoul
# 업로드 이미지는 S3 구현 전까지 로컬 디스크에 저장되므로 볼륨으로 마운트해야 재배포 후에도 남는다.
VOLUME ["/app/uploads"]
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-Duser.timezone=Asia/Seoul", "-jar", "app.jar"]
