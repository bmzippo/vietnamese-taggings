# Vietnamese Tagging Service - Deployment Guide

## 🚀 Tổng quan

Vietnamese Tagging Service là hệ thống AI phân tích và gắn thẻ văn bản tiếng Việt sử dụng:
- **VnCoreNLP**: Vietnamese NLP toolkit
- **PhoBERT**: Pre-trained Vietnamese BERT model
- **Spring Boot**: REST API framework
- **Java 17**: Application runtime
- **Java 8**: VnCoreNLP compatibility
- **Python 3.11**: AI model processing

## 📋 Yêu cầu hệ thống

### Minimum Requirements:
- **RAM**: 8GB (16GB recommended)
- **CPU**: 4 cores (8 cores recommended)
- **Storage**: 10GB free space
- **OS**: Ubuntu 20.04+, CentOS 8+, macOS 10.15+

### Software Requirements:
- Java 17 (application)
- Java 8 (VnCoreNLP)
- Python 3.11+
- Maven 3.6+
- Git

---

## 🛠 Bước 1: Chuẩn bị môi trường

### 1.1 Cài đặt Java (Ubuntu/CentOS)

```bash
# Install Java 17
sudo apt update
sudo apt install openjdk-17-jdk

# Install Java 8 for VnCoreNLP
sudo apt install openjdk-8-jdk

# Verify installations
java -version
/usr/lib/jvm/java-8-openjdk-amd64/bin/java -version
```

### 1.2 Cài đặt Python và dependencies

```bash
# Install Python 3.11
sudo apt install python3.11 python3.11-pip python3.11-venv

# Create virtual environment
python3.11 -m venv /opt/vietnamese-tagging/venv
source /opt/vietnamese-tagging/venv/bin/activate

# Install required packages
pip install torch transformers scikit-learn numpy
```

### 1.3 Cài đặt Maven

```bash
# Ubuntu/Debian
sudo apt install maven

# CentOS/RHEL
sudo yum install maven

# Verify
mvn -version
```

---

## 📁 Bước 2: Chuẩn bị AI Models

### 2.1 Tạo thư mục models

```bash
sudo mkdir -p /opt/aimodels
sudo chown $USER:$USER /opt/aimodels
```

### 2.2 Download VnCoreNLP

```bash
cd /opt/aimodels
mkdir -p vncorenlp
cd vncorenlp

# Download VnCoreNLP JAR
wget https://github.com/vncorenlp/VnCoreNLP/releases/download/v1.1.1/VnCoreNLP-1.1.1.jar

# Download Vietnamese models
wget https://github.com/vncorenlp/VnCoreNLP/releases/download/v1.1.1/vi-vocab
wget https://github.com/vncorenlp/VnCoreNLP/releases/download/v1.1.1/wordsegmenter.rdr

# Verify files
ls -la
# Should see: VnCoreNLP-1.1.1.jar, vi-vocab, wordsegmenter.rdr
```

### 2.3 Download PhoBERT

```bash
cd /opt/aimodels
git clone https://huggingface.co/vinai/phobert-base
cd phobert-base

# Verify model files
ls -la
# Should see: config.json, pytorch_model.bin, tokenizer.json, vocab.txt
```

---

## 📦 Bước 3: Deploy ứng dụng

### 3.1 Clone source code

```bash
cd /opt
sudo git clone <your-repo-url> vietnamese-tagging-service
sudo chown -R $USER:$USER vietnamese-tagging-service
cd vietnamese-tagging-service
```

### 3.2 Cấu hình application.yml

```bash
# Edit production config
nano src/main/resources/application.yml
```

```yaml
server:
  port: 8080
  servlet:
    context-path: /api

spring:
  application:
    name: vietnamese-tagging-service
  profiles:
    active: production

# AI Model paths - UPDATE THESE PATHS
ai:
  models:
    vncorenlp:
      jar-path: "/opt/aimodels/vncorenlp/VnCoreNLP-1.1.1.jar"
      models-path: "/opt/aimodels/vncorenlp/"
    phobert:
      model-path: "/opt/aimodels/phobert-base/"
  
  processing:
    timeout-seconds: 30
    max-threads: 4

# Database (H2 for caching)
spring:
  datasource:
    url: jdbc:h2:file:/opt/vietnamese-tagging-service/data/cache
    driver-class-name: org.h2.Driver
    username: sa
    password: 
  jpa:
    database-platform: org.hibernate.dialect.H2Dialect
    hibernate:
      ddl-auto: update

# Logging
logging:
  level:
    com.omc.llm.tagging: INFO
    org.springframework: WARN
  file:
    name: /opt/vietnamese-tagging-service/logs/app.log
  pattern:
    file: "%d{yyyy-MM-dd HH:mm:ss} [%thread] %-5level %logger{36} - %msg%n"
```

### 3.3 Build application

```bash
cd /opt/vietnamese-tagging-service

# Build JAR
mvn clean package -DskipTests

# Verify JAR
ls -la target/vietnamese-tagging-1.0-SNAPSHOT.jar
```

---

## 🔧 Bước 4: Tạo systemd service

### 4.1 Tạo user service

```bash
sudo useradd -r -s /bin/false vietnamese-tagging
sudo mkdir -p /opt/vietnamese-tagging-service/{logs,data}
sudo chown -R vietnamese-tagging:vietnamese-tagging /opt/vietnamese-tagging-service
```

### 4.2 Tạo service file

```bash
sudo nano /etc/systemd/system/vietnamese-tagging.service
```

```ini
[Unit]
Description=Vietnamese Tagging Service
After=network.target

[Service]
Type=simple
User=vietnamese-tagging
Group=vietnamese-tagging
WorkingDirectory=/opt/vietnamese-tagging-service

# Environment variables
Environment=JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
Environment=JAVA_8_HOME=/usr/lib/jvm/java-8-openjdk-amd64
Environment=PYTHON_PATH=/opt/vietnamese-tagging/venv/bin/python3

# JVM Options for production
Environment=JAVA_OPTS="-Xmx4g -Xms2g -XX:+UseG1GC -XX:+UseStringDeduplication"

# Application command
ExecStart=/usr/lib/jvm/java-17-openjdk-amd64/bin/java $JAVA_OPTS -jar target/vietnamese-tagging-1.0-SNAPSHOT.jar

# Restart policy
Restart=always
RestartSec=10

# Logging
StandardOutput=append:/opt/vietnamese-tagging-service/logs/service.log
StandardError=append:/opt/vietnamese-tagging-service/logs/service-error.log

# Security
NoNewPrivileges=yes
PrivateTmp=yes
ProtectHome=yes
ProtectSystem=strict
ReadWritePaths=/opt/vietnamese-tagging-service

[Install]
WantedBy=multi-user.target
```

### 4.3 Enable và start service

```bash
# Reload systemd
sudo systemctl daemon-reload

# Enable service
sudo systemctl enable vietnamese-tagging

# Start service
sudo systemctl start vietnamese-tagging

# Check status
sudo systemctl status vietnamese-tagging

# View logs
sudo journalctl -u vietnamese-tagging -f
```

---

## 🌐 Bước 5: Cấu hình Nginx (Reverse Proxy)

### 5.1 Cài đặt Nginx

```bash
# Ubuntu/Debian
sudo apt install nginx

# CentOS/RHEL
sudo yum install nginx
```

### 5.2 Cấu hình Nginx

```bash
sudo nano /etc/nginx/sites-available/vietnamese-tagging
```

```nginx
server {
    listen 80;
    server_name your-domain.com;  # UPDATE THIS

    # Rate limiting
    limit_req_zone $binary_remote_addr zone=api:10m rate=10r/m;
    
    location /api/ {
        # Rate limiting
        limit_req zone=api burst=5 nodelay;
        
        # Proxy to Spring Boot
        proxy_pass http://localhost:8080/api/;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        
        # Timeouts (AI processing takes time)
        proxy_connect_timeout 60s;
        proxy_send_timeout 60s;
        proxy_read_timeout 60s;
        
        # Buffer sizes
        proxy_buffer_size 4k;
        proxy_buffers 8 4k;
        proxy_busy_buffers_size 8k;
    }
    
    # Health check endpoint
    location /health {
        access_log off;
        proxy_pass http://localhost:8080/api/v1/tagging/health;
    }
    
    # Security headers
    add_header X-Frame-Options "SAMEORIGIN" always;
    add_header X-XSS-Protection "1; mode=block" always;
    add_header X-Content-Type-Options "nosniff" always;
    add_header Referrer-Policy "no-referrer-when-downgrade" always;
}
```

### 5.3 Enable site

```bash
# Enable site
sudo ln -s /etc/nginx/sites-available/vietnamese-tagging /etc/nginx/sites-enabled/

# Test configuration
sudo nginx -t

# Restart Nginx
sudo systemctl restart nginx
```

---

## 🔒 Bước 6: SSL/HTTPS (Optional nhưng recommended)

### 6.1 Cài đặt Certbot

```bash
sudo apt install certbot python3-certbot-nginx
```

### 6.2 Tạo SSL certificate

```bash
sudo certbot --nginx -d your-domain.com
```

---

## 📊 Bước 7: Monitoring và Logging

### 7.1 Cấu hình log rotation

```bash
sudo nano /etc/logrotate.d/vietnamese-tagging
```

```
/opt/vietnamese-tagging-service/logs/*.log {
    daily
    missingok
    rotate 30
    compress
    delaycompress
    notifempty
    copytruncate
    su vietnamese-tagging vietnamese-tagging
}
```

### 7.2 Health check script

```bash
nano /opt/vietnamese-tagging-service/health-check.sh
```

```bash
#!/bin/bash
HEALTH_URL="http://localhost:8080/api/v1/tagging/health"
RESPONSE=$(curl -s -o /dev/null -w "%{http_code}" $HEALTH_URL)

if [ $RESPONSE -eq 200 ]; then
    echo "Service is healthy"
    exit 0
else
    echo "Service is unhealthy (HTTP $RESPONSE)"
    exit 1
fi
```

```bash
chmod +x /opt/vietnamese-tagging-service/health-check.sh
```

### 7.3 Cron job cho health check

```bash
# Add to crontab
crontab -e

# Check every 5 minutes
*/5 * * * * /opt/vietnamese-tagging-service/health-check.sh >> /opt/vietnamese-tagging-service/logs/health.log 2>&1
```

---

## 🧪 Bước 8: Testing deployment

### 8.1 Test health endpoint

```bash
curl -X GET http://your-domain.com/health
# Expected: {"status":"healthy","timestamp":...}
```

### 8.2 Test tagging endpoint

```bash
curl -X POST http://your-domain.com/api/v1/tagging/generate \
  -H "Content-Type: application/json" \
  -d '{"userSearchQuery": "điện thoại Samsung", "productContent": "Điện thoại Samsung Galaxy S23 với camera chất lượng cao"}'
```

### 8.3 Load testing (optional)

```bash
# Install apache bench
sudo apt install apache2-utils

# Simple load test
ab -n 100 -c 10 -T 'application/json' -p test-payload.json http://your-domain.com/api/v1/tagging/generate
```

---

## 🔧 Bước 9: Production tuning

### 9.1 JVM tuning

Edit `/etc/systemd/system/vietnamese-tagging.service`:

```ini
# For 16GB RAM server
Environment=JAVA_OPTS="-Xmx8g -Xms4g -XX:+UseG1GC -XX:+UseStringDeduplication -XX:MaxGCPauseMillis=200"

# For 8GB RAM server
Environment=JAVA_OPTS="-Xmx4g -Xms2g -XX:+UseG1GC -XX:+UseStringDeduplication"
```

### 9.2 OS tuning

```bash
# Increase file descriptors
echo "vietnamese-tagging soft nofile 65536" | sudo tee -a /etc/security/limits.conf
echo "vietnamese-tagging hard nofile 65536" | sudo tee -a /etc/security/limits.conf

# Optimize TCP settings
echo "net.core.somaxconn = 65536" | sudo tee -a /etc/sysctl.conf
echo "net.ipv4.tcp_max_syn_backlog = 65536" | sudo tee -a /etc/sysctl.conf
sudo sysctl -p
```

---

## 📱 Bước 10: API Documentation cho client

### 10.1 API Endpoints

```
Base URL: https://your-domain.com/api

GET  /v1/tagging/health          - Health check
POST /v1/tagging/generate        - Single product tagging
POST /v1/tagging/bulk           - Bulk tagging (multiple products)
```

### 10.2 Example client code

**Python:**
```python
import requests

def tag_product(query, content):
    url = "https://your-domain.com/api/v1/tagging/generate"
    payload = {
        "userSearchQuery": query,
        "productContent": content
    }
    response = requests.post(url, json=payload, timeout=60)
    return response.json()

# Usage
result = tag_product("áo thun", "Áo thun nam cotton chất lượng cao")
print(result['explicitTags'])
```

**JavaScript:**
```javascript
async function tagProduct(query, content) {
    const response = await fetch('https://your-domain.com/api/v1/tagging/generate', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
            userSearchQuery: query,
            productContent: content
        })
    });
    return response.json();
}

// Usage
const result = await tagProduct('áo thun', 'Áo thun nam cotton chất lượng cao');
console.log(result.explicitTags);
```

---

## 🚨 Troubleshooting

### Common issues:

1. **Service không start được:**
   ```bash
   sudo journalctl -u vietnamese-tagging -n 50
   ```

2. **AI models không load được:**
   ```bash
   ls -la /opt/aimodels/
   sudo chown -R vietnamese-tagging:vietnamese-tagging /opt/aimodels/
   ```

3. **Out of memory:**
   - Giảm `-Xmx` trong JAVA_OPTS
   - Kiểm tra RAM usage: `free -h`

4. **Slow response:**
   - Tăng timeout trong nginx config
   - Monitor CPU: `top -u vietnamese-tagging`

5. **Permission errors:**
   ```bash
   sudo chown -R vietnamese-tagging:vietnamese-tagging /opt/vietnamese-tagging-service/
   ```

---

## 📞 Support

- **Service logs**: `/opt/vietnamese-tagging-service/logs/`
- **System logs**: `sudo journalctl -u vietnamese-tagging`
- **Health check**: `https://your-domain.com/health`
- **API docs**: Available in this deployment guide

---

**🎉 Deployment hoàn tất!** 

Vietnamese Tagging Service đã sẵn sàng phục vụ với:
- ✅ High availability với systemd
- ✅ Reverse proxy với Nginx
- ✅ SSL/HTTPS security
- ✅ Monitoring và logging
- ✅ Production-ready configuration
