# Use an official Java runtime as a base image
FROM openjdk:17-jdk-slim

# Set the working directory inside the container
WORKDIR /app

RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/

# Copy the built JAR file into the container
COPY out/artifacts/Subscriber_jar/Subscriber.jar /app/Subscriber.jar

# Expose the application port
EXPOSE 8080

# Run the application
CMD ["sh", "-c", "SUBSCRIBER_IP=$(curl -s http://169.254.169.254/latest/meta-data/public-ipv4) && \
  java -jar /app/Subscriber.jar \
  --coordinator.url=http://coordinator-sports-notification.click:8080 \
  --subscriber.url=http://$SUBSCRIBER_IP \
  --server.port=8080"]
