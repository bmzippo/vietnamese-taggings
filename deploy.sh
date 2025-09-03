#!/bin/bash

# Vietnamese Tagging Service - Quick Deploy Script
# This script automates the deployment process

set -e  # Exit on any error

echo "🚀 Vietnamese Tagging Service - Quick Deploy"
echo "============================================"

# Configuration
INSTALL_DIR="/opt/vietnamese-tagging-service"
MODELS_DIR="/opt/aimodels"
SERVICE_USER="vietnamese-tagging"

# Check if running as root
if [ "$EUID" -ne 0 ]; then
    echo "❌ Please run as root (use sudo)"
    exit 1
fi

echo "📋 Step 1: Installing system dependencies..."

# Update system
apt update

# Install Java 17 and 8
apt install -y openjdk-17-jdk openjdk-8-jdk

# Install Python 3.11
apt install -y python3.11 python3.11-pip python3.11-venv

# Install Maven
apt install -y maven

# Install Git and curl
apt install -y git curl wget

# Install Nginx
apt install -y nginx

echo "✅ System dependencies installed"

echo "👤 Step 2: Creating service user..."

# Create service user
if ! id "$SERVICE_USER" &>/dev/null; then
    useradd -r -s /bin/false $SERVICE_USER
    echo "✅ User $SERVICE_USER created"
else
    echo "ℹ️  User $SERVICE_USER already exists"
fi

echo "📁 Step 3: Creating directories..."

# Create directories
mkdir -p $INSTALL_DIR/{logs,data}
mkdir -p $MODELS_DIR/{vncorenlp,phobert-base}

# Set permissions
chown -R $SERVICE_USER:$SERVICE_USER $INSTALL_DIR
chown -R $SERVICE_USER:$SERVICE_USER $MODELS_DIR

echo "✅ Directories created"

echo "🤖 Step 4: Downloading AI models..."

# Download VnCoreNLP
cd $MODELS_DIR/vncorenlp
if [ ! -f "VnCoreNLP-1.1.1.jar" ]; then
    echo "Downloading VnCoreNLP JAR..."
    wget -q https://github.com/vncorenlp/VnCoreNLP/releases/download/v1.1.1/VnCoreNLP-1.1.1.jar
fi

if [ ! -f "vi-vocab" ]; then
    echo "Downloading Vietnamese vocabulary..."
    wget -q https://github.com/vncorenlp/VnCoreNLP/releases/download/v1.1.1/vi-vocab
fi

if [ ! -f "wordsegmenter.rdr" ]; then
    echo "Downloading word segmentation model..."
    wget -q https://github.com/vncorenlp/VnCoreNLP/releases/download/v1.1.1/wordsegmenter.rdr
fi

# Download PhoBERT (this might take a while)
cd $MODELS_DIR
if [ ! -d "phobert-base/.git" ]; then
    echo "Downloading PhoBERT model (this may take several minutes)..."
    git clone https://huggingface.co/vinai/phobert-base
fi

echo "✅ AI models downloaded"

echo "🐍 Step 5: Setting up Python environment..."

# Create Python virtual environment
if [ ! -d "$INSTALL_DIR/venv" ]; then
    python3.11 -m venv $INSTALL_DIR/venv
    source $INSTALL_DIR/venv/bin/activate
    
    # Install Python packages
    pip install --upgrade pip
    pip install torch transformers scikit-learn numpy
    
    # Set ownership
    chown -R $SERVICE_USER:$SERVICE_USER $INSTALL_DIR/venv
    
    echo "✅ Python environment created"
else
    echo "ℹ️  Python environment already exists"
fi

echo "📦 Step 6: Deploying application..."

# Check if source code exists
if [ ! -f "$INSTALL_DIR/pom.xml" ]; then
    echo "❌ Source code not found in $INSTALL_DIR"
    echo "Please copy your Vietnamese Tagging Service source code to $INSTALL_DIR"
    echo "Then run this script again"
    exit 1
fi

# Build application
cd $INSTALL_DIR
sudo -u $SERVICE_USER mvn clean package -DskipTests

if [ ! -f "target/vietnamese-tagging-1.0-SNAPSHOT.jar" ]; then
    echo "❌ Build failed - JAR file not found"
    exit 1
fi

echo "✅ Application built successfully"

echo "⚙️  Step 7: Creating systemd service..."

# Create systemd service file
cat > /etc/systemd/system/vietnamese-tagging.service << EOF
[Unit]
Description=Vietnamese Tagging Service
After=network.target

[Service]
Type=simple
User=$SERVICE_USER
Group=$SERVICE_USER
WorkingDirectory=$INSTALL_DIR

Environment=JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
Environment=JAVA_8_HOME=/usr/lib/jvm/java-8-openjdk-amd64
Environment=PYTHON_PATH=$INSTALL_DIR/venv/bin/python3
Environment=JAVA_OPTS="-Xmx4g -Xms2g -XX:+UseG1GC -XX:+UseStringDeduplication"

ExecStart=/usr/lib/jvm/java-17-openjdk-amd64/bin/java \$JAVA_OPTS -jar target/vietnamese-tagging-1.0-SNAPSHOT.jar

Restart=always
RestartSec=10

StandardOutput=append:$INSTALL_DIR/logs/service.log
StandardError=append:$INSTALL_DIR/logs/service-error.log

NoNewPrivileges=yes
PrivateTmp=yes
ProtectHome=yes
ProtectSystem=strict
ReadWritePaths=$INSTALL_DIR

[Install]
WantedBy=multi-user.target
EOF

# Reload systemd and enable service
systemctl daemon-reload
systemctl enable vietnamese-tagging

echo "✅ Systemd service created"

echo "🌐 Step 8: Configuring Nginx..."

# Create Nginx configuration
cat > /etc/nginx/sites-available/vietnamese-tagging << 'EOF'
server {
    listen 80;
    server_name _;  # Accept any domain name
    
    # Rate limiting
    limit_req_zone $binary_remote_addr zone=api:10m rate=10r/m;
    
    location /api/ {
        limit_req zone=api burst=5 nodelay;
        
        proxy_pass http://localhost:8080/api/;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        
        proxy_connect_timeout 60s;
        proxy_send_timeout 60s;
        proxy_read_timeout 60s;
        
        proxy_buffer_size 4k;
        proxy_buffers 8 4k;
        proxy_busy_buffers_size 8k;
    }
    
    location /health {
        access_log off;
        proxy_pass http://localhost:8080/api/v1/tagging/health;
    }
    
    add_header X-Frame-Options "SAMEORIGIN" always;
    add_header X-XSS-Protection "1; mode=block" always;
    add_header X-Content-Type-Options "nosniff" always;
}
EOF

# Enable site
ln -sf /etc/nginx/sites-available/vietnamese-tagging /etc/nginx/sites-enabled/
rm -f /etc/nginx/sites-enabled/default

# Test and restart Nginx
nginx -t
systemctl restart nginx

echo "✅ Nginx configured"

echo "📝 Step 9: Setting up logging..."

# Create log rotation
cat > /etc/logrotate.d/vietnamese-tagging << EOF
$INSTALL_DIR/logs/*.log {
    daily
    missingok
    rotate 30
    compress
    delaycompress
    notifempty
    copytruncate
    su $SERVICE_USER $SERVICE_USER
}
EOF

echo "✅ Log rotation configured"

echo "🚀 Step 10: Starting services..."

# Start Vietnamese Tagging Service
systemctl start vietnamese-tagging

# Wait a moment for startup
sleep 5

# Check service status
if systemctl is-active --quiet vietnamese-tagging; then
    echo "✅ Vietnamese Tagging Service started successfully"
else
    echo "❌ Service failed to start. Check logs:"
    echo "   sudo journalctl -u vietnamese-tagging -n 20"
    exit 1
fi

echo ""
echo "🎉 Deployment completed successfully!"
echo ""
echo "📋 Service Information:"
echo "   Status: systemctl status vietnamese-tagging"
echo "   Logs:   tail -f $INSTALL_DIR/logs/service.log"
echo "   Health: curl http://localhost/health"
echo ""
echo "🧪 Test the API:"
echo "   curl -X POST http://localhost/api/v1/tagging/generate \\"
echo "     -H 'Content-Type: application/json' \\"
echo "     -d '{\"userSearchQuery\": \"áo thun\", \"productContent\": \"Áo thun nam cotton chất lượng cao\"}'"
echo ""
echo "📖 For more information, see DEPLOY.md"
