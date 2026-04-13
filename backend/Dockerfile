FROM alpine/java:21-jre
COPY build/libs/icvanalysis-boot.jar app.jar
RUN apk add argon2-dev
ENTRYPOINT ["java","-jar","/app.jar"]