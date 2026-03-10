# Use official OpenJDK base image
FROM openjdk:17-jdk-slim

# Set working directory
WORKDIR /app

# Set environment variables
# - Region is safe to bake into the image.
# - Credentials must NEVER be baked into the image; rely on an IAM role (EC2 instance profile)
#   or provide credentials at runtime via environment variables / ~/.aws (local dev).
ENV AWS_REGION=us-west-2

# Update package list and install curl
RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*

# Copy JAR file into the container
COPY out/artifacts/sports_notification_jar/sports-notification.jar /app/sports-notification.jar

# Expose the necessary port (Change if needed)
EXPOSE 8080

# Command to run the Coordinator service
CMD ["java", "-jar", "/app/sports-notification.jar", "--spring.profiles.active=coordinator"]
