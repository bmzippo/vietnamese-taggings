# Vietnamese Tagging Service 🏷️

**AI-powered Vietnamese product tagging service with two deployment options**

[![Java](https://img.shields.io/badge/Java-17-orange.svg)](https://openjdk.java.net/projects/jdk/17/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.1.5-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![AI Models](https://img.shields.io/badge/AI-VnCoreNLP%20%2B%20PhoBERT-blue.svg)](https://github.com/VinAIResearch/PhoBERT)
[![License](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

## 📋 Overview

This repository provides two versions of a Vietnamese product tagging service:

1. **🔄 Original Version** (Java + Python) - Full AI features with Python processors
2. **🚀 Pure Java Version** - Simplified deployment with ONNX Runtime

Both versions use real AI models (VnCoreNLP + PhoBERT) for semantic Vietnamese product tagging.

## 🏗️ Repository Structure

```
vietnamese-tagging/
├── 📁 Original Version (Java + Python)
│   ├── src/main/java/          # Spring Boot application
│   ├── scripts/                # Python AI processors
│   ├── pom.xml                 # Maven dependencies
│   └── DEPLOY.md               # Original deployment guide
│
├── 📁 vietnamese-tagging-pure-java/
│   ├── src/main/java/          # Pure Java implementation
│   ├── setup-models.sh         # ONNX model conversion
│   ├── DEPLOY_PURE_JAVA.md     # Pure Java deployment
│   └── README.md               # Pure Java documentation
│
├── 📄 Deployment & Integration
│   ├── deploy.sh               # Automated deployment script
│   ├── verify-deployment.sh    # Post-deployment verification
│   ├── CLIENT_INTEGRATION.md   # API integration guide
│   ├── Dockerfile              # Container deployment
│   └── docker-compose.yml      # Multi-service setup
│
└── 📚 Documentation
    ├── README.md               # This file
    ├── DEPLOY.md               # Original deployment guide
    └── DEPLOY_PURE_JAVA.md     # Pure Java deployment guide
```

## 🚀 Quick Start

### Option 1: Pure Java (Recommended for Production)
```bash
# Navigate to Pure Java version
cd vietnamese-tagging-pure-java

# Build project
mvn clean package -DskipTests

# Setup AI models (converts to ONNX)
./setup-models.sh

# Run application
java -jar target/vietnamese-tagging-pure-java-1.0-SNAPSHOT.jar

# Test API
curl http://localhost:8080/api/v1/tagging/health
```

### Option 2: Original Version (Full Features)
```bash
# Build Java application
mvn clean package -DskipTests

# Setup Python environment
pip3 install torch transformers vncorenlp

# Run application
java -jar target/vietnamese-tagging-1.0-SNAPSHOT.jar

# Test API
curl http://localhost:8080/api/v1/tagging/health
```

## ⚡ Performance Comparison

| Feature | Original (Java+Python) | Pure Java |
|---------|----------------------|-----------|
| **Runtime** | Java 17 + Java 8 + Python 3.11 | Java 17 only |
| **Startup Time** | 45+ seconds | 15 seconds |
| **Memory Usage** | 4GB+ | 2GB |
| **Deployment** | Complex multi-runtime | Single JAR |
| **Dependencies** | 50+ packages | 10 JARs |
| **Maintenance** | High complexity | Low complexity |

## 🤖 AI Models

### VnCoreNLP
- **Function**: Vietnamese tokenization, POS tagging, NER
- **Original**: JAR file + Python wrapper
- **Pure Java**: Stanford CoreNLP integration

### PhoBERT
- **Function**: Semantic tag extraction and contextual understanding
- **Original**: PyTorch model via Python
- **Pure Java**: ONNX Runtime for native Java inference

## � API Endpoints

All versions provide the same REST API:

```http
# Health check
GET /api/v1/tagging/health

# Single product tagging
POST /api/v1/tagging/generate
{
  "userSearchQuery": "áo thun nam",
  "productContent": "Áo thun nam cotton chất lượng cao"
}

# Bulk processing
POST /api/v1/tagging/bulk
{
  "requests": {
    "product1": {
      "userSearchQuery": "điện thoại Samsung",
      "productContent": "Điện thoại Samsung Galaxy S23"
    }
  }
}
```

## 🛠️ Deployment Options

### 1. Automated Deployment (Ubuntu/CentOS)
```bash
# Original version
sudo ./deploy.sh

# Verify deployment
sudo ./verify-deployment.sh
```

### 2. Docker Deployment
```bash
# Build and run
docker-compose up -d

# Check status
docker-compose ps
```

### 3. Manual Deployment
Follow detailed guides:
- Original: [`DEPLOY.md`](DEPLOY.md)
- Pure Java: [`vietnamese-tagging-pure-java/DEPLOY_PURE_JAVA.md`](vietnamese-tagging-pure-java/DEPLOY_PURE_JAVA.md)

## � Configuration

### Production Settings
```yaml
# application-production.yml
ai:
  models:
    phobert:
      model-path: "/opt/aimodels/phobert-base/"
    vncorenlp:
      jar-path: "/opt/aimodels/vncorenlp/VnCoreNLP-1.1.1.jar"
      
server:
  port: 8080
  
spring:
  profiles:
    active: production
```

### JVM Tuning
```bash
# For production servers
JAVA_OPTS="-Xmx4g -Xms2g -XX:+UseG1GC -XX:MaxGCPauseMillis=100"
```

## 🧪 Testing

### API Testing
```bash
# Test single tagging
curl -X POST http://localhost:8080/api/v1/tagging/generate \
  -H "Content-Type: application/json" \
  -d '{"userSearchQuery": "áo thun", "productContent": "Áo thun nam cotton"}'

# Load testing
ab -n 100 -c 10 -T 'application/json' \
  -p test-payload.json http://localhost:8080/api/v1/tagging/generate
```

### Sample Responses
```json
{
  "explicitTags": ["áo", "thun", "nam", "cotton", "thời trang"],
  "semanticTags": [
    {"tag": "clothing", "confidence": 0.9, "source": "phobert"},
    {"tag": "men's fashion", "confidence": 0.8, "source": "combined"}
  ],
  "entityTags": [
    {"entity": "cotton", "type": "MATERIAL", "confidence": 0.85}
  ],
  "metadata": {
    "processingTimeMs": 450,
    "modelVersion": "pure-java-1.0",
    "fromCache": false
  }
}
```

## 🔍 Monitoring

### Health Monitoring
```bash
# Application health
curl http://localhost/health

# Service status
sudo systemctl status vietnamese-tagging

# Resource monitoring
htop
free -h
```

### Logging
```bash
# Application logs
tail -f /opt/vietnamese-tagging-service/logs/app.log

# System logs
sudo journalctl -u vietnamese-tagging -f
```

## 📚 Documentation

- **[DEPLOY.md](DEPLOY.md)** - Complete deployment guide (Original)
- **[DEPLOY_PURE_JAVA.md](vietnamese-tagging-pure-java/DEPLOY_PURE_JAVA.md)** - Pure Java deployment
- **[CLIENT_INTEGRATION.md](CLIENT_INTEGRATION.md)** - API integration examples
- **[Pure Java README](vietnamese-tagging-pure-java/README.md)** - Pure Java version details

## 🤝 Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Ensure all tests pass
5. Submit a pull request

### Development Guidelines
- Follow Google Java Style Guide
- Add tests for new features
- Update documentation
- Benchmark performance changes

## 🚨 Troubleshooting

### Common Issues

1. **OutOfMemoryError**
   ```bash
   # Increase heap size
   export JAVA_OPTS="-Xmx4g -Xms2g"
   ```

2. **AI Models Not Loading**
   ```bash
   # Check model files
   ls -la /opt/aimodels/
   
   # Re-run setup
   ./setup-models.sh  # Pure Java
   # or check Python env for original
   ```

3. **Slow Performance**
   ```bash
   # Enable GC logging
   export JAVA_OPTS="$JAVA_OPTS -XX:+PrintGC"
   
   # Monitor resources
   htop && free -h
   ```

## 📄 License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

## � Features

- ✅ **Pure AI Processing**: Real VnCoreNLP + PhoBERT models
- ✅ **Dual Deployment**: Original vs Pure Java options
- ✅ **Production Ready**: Systemd + Nginx + Docker
- ✅ **High Performance**: Optimized for Vietnamese text
- ✅ **Semantic Understanding**: Context-aware tagging
- ✅ **Bulk Processing**: Handle multiple products
- ✅ **Comprehensive Monitoring**: Health checks + logging
- ✅ **Client SDKs**: Python, JavaScript, PHP examples

## 🆘 Support

- **Issues**: Create GitHub issue with logs and environment details
- **Documentation**: Check deployment guides for your version
- **Performance**: Use profiling tools (JProfiler, VisualVM)
- **API**: Test with `/health` and `/info` endpoints

---

**🚀 Deployment Recommendation**: Use **Pure Java version** for production deployment due to simplified dependencies and better performance.

**⚠️ Important**: This service uses only real AI models. No hardcoded logic or fallback patterns are implemented. All tags are generated through VnCoreNLP and PhoBERT processing.
