# Vietnamese Tagging Service - Dockerfile
FROM openjdk:17-jdk-slim

# Install Java 8 for VnCoreNLP compatibility
RUN apt-get update && \
    apt-get install -y openjdk-8-jdk python3.11 python3.11-pip curl wget && \
    apt-get clean && \
    rm -rf /var/lib/apt/lists/*

# Set environment variables
ENV JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
ENV JAVA_8_HOME=/usr/lib/jvm/java-8-openjdk-amd64
ENV PYTHON_HOME=/usr/bin/python3.11

# Create application user
RUN useradd -r -s /bin/false vietnamese-tagging

# Create directories
RUN mkdir -p /opt/vietnamese-tagging-service/logs /opt/vietnamese-tagging-service/data /opt/aimodels

# Install Python packages
RUN pip3.11 install torch transformers scikit-learn numpy

# Copy AI models (these need to be downloaded separately)
# COPY models/vncorenlp/ /opt/aimodels/vncorenlp/
# COPY models/phobert-base/ /opt/aimodels/phobert-base/

# Copy application
WORKDIR /opt/vietnamese-tagging-service
COPY target/vietnamese-tagging-1.0-SNAPSHOT.jar app.jar
COPY scripts/ scripts/
COPY src/main/resources/application-production.yml application.yml

# Set permissions
RUN chown -R vietnamese-tagging:vietnamese-tagging /opt/vietnamese-tagging-service /opt/aimodels

# Switch to application user
USER vietnamese-tagging

# Expose port
EXPOSE 8080

# Health check
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD curl -f http://localhost:8080/api/v1/tagging/health || exit 1

# JVM options for production
ENV JAVA_OPTS="-Xmx4g -Xms2g -XX:+UseG1GC -XX:+UseStringDeduplication -XX:MaxGCPauseMillis=200"

# Start application
CMD ["sh", "-c", "java $JAVA_OPTS -jar app.jar --spring.profiles.active=production"]
