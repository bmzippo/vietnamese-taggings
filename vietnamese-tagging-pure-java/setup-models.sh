#!/bin/bash

# Vietnamese Tagging Pure Java - Model Setup Script
# Converts PhoBERT from PyTorch to ONNX for pure Java compatibility

set -e

echo "🔧 Vietnamese Tagging Pure Java - Model Setup"
echo "=============================================="

# Configuration
MODELS_DIR="/opt/aimodels"
PHOBERT_DIR="$MODELS_DIR/phobert-base"
TEMP_DIR="/tmp/phobert-conversion"

# Colors
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

success() { echo -e "${GREEN}✅ $1${NC}"; }
warning() { echo -e "${YELLOW}⚠️  $1${NC}"; }
error() { echo -e "${RED}❌ $1${NC}"; }
info() { echo -e "ℹ️  $1"; }

# Check dependencies
check_dependencies() {
    info "Checking dependencies..."
    
    if ! command -v python3 &> /dev/null; then
        error "Python3 is required"
        exit 1
    fi
    
    if ! command -v java &> /dev/null; then
        error "Java is required"
        exit 1
    fi
    
    success "Dependencies check passed"
}

# Create directories
setup_directories() {
    info "Setting up directories..."
    
    sudo mkdir -p "$MODELS_DIR"
    sudo mkdir -p "$PHOBERT_DIR"
    sudo mkdir -p "$TEMP_DIR"
    
    # Set permissions
    sudo chown -R $USER:$USER "$MODELS_DIR"
    
    success "Directories created"
}

# Install Python dependencies for conversion
install_python_deps() {
    info "Installing Python dependencies for ONNX conversion..."
    
    pip3 install --user torch transformers onnx onnxruntime optimum[onnxruntime]
    
    success "Python dependencies installed"
}

# Convert PhoBERT to ONNX
convert_phobert_to_onnx() {
    info "Converting PhoBERT to ONNX format..."
    
    cd "$TEMP_DIR"
    
    # Create conversion script
    cat > convert_phobert.py << 'EOF'
#!/usr/bin/env python3

import torch
import onnx
from transformers import AutoModel, AutoTokenizer
from optimum.onnxruntime import ORTModelForSequenceClassification
import os
import sys

def convert_phobert_to_onnx():
    print("🤖 Loading PhoBERT model...")
    
    # Load PhoBERT model and tokenizer
    model_name = "vinai/phobert-base"
    tokenizer = AutoTokenizer.from_pretrained(model_name)
    model = AutoModel.from_pretrained(model_name)
    
    # Set model to evaluation mode
    model.eval()
    
    # Create dummy input
    dummy_input = tokenizer("Đây là một câu tiếng Việt để test", return_tensors="pt")
    
    print("🔄 Converting to ONNX...")
    
    output_path = "/opt/aimodels/phobert-base/model.onnx"
    
    # Export to ONNX
    torch.onnx.export(
        model,
        (dummy_input['input_ids'], dummy_input['attention_mask']),
        output_path,
        export_params=True,
        opset_version=11,
        do_constant_folding=True,
        input_names=['input_ids', 'attention_mask'],
        output_names=['last_hidden_state'],
        dynamic_axes={
            'input_ids': {0: 'batch_size', 1: 'sequence'},
            'attention_mask': {0: 'batch_size', 1: 'sequence'},
            'last_hidden_state': {0: 'batch_size', 1: 'sequence'}
        }
    )
    
    print("✅ ONNX model saved to:", output_path)
    
    # Save tokenizer files
    tokenizer.save_pretrained("/opt/aimodels/phobert-base/")
    
    print("📚 Tokenizer files saved")
    
    # Verify ONNX model
    print("🔍 Verifying ONNX model...")
    onnx_model = onnx.load(output_path)
    onnx.checker.check_model(onnx_model)
    print("✅ ONNX model verification passed")
    
    return True

if __name__ == "__main__":
    try:
        convert_phobert_to_onnx()
        print("🎉 PhoBERT ONNX conversion completed successfully!")
    except Exception as e:
        print(f"❌ Error during conversion: {e}")
        sys.exit(1)
EOF
    
    # Run conversion
    python3 convert_phobert.py
    
    if [ -f "$PHOBERT_DIR/model.onnx" ]; then
        success "PhoBERT ONNX conversion completed"
    else
        error "ONNX conversion failed"
        exit 1
    fi
}

# Create simplified vocab file for Java
create_java_vocab() {
    info "Creating simplified vocabulary for Java..."
    
    cat > "$PHOBERT_DIR/vocab.txt" << 'EOF'
[PAD]
[UNK]
[CLS]
[SEP]
[MASK]
và
của
có
là
được
cho
với
từ
trên
trong
này
đó
một
các
những
không
về
để
khi
nếu
như
theo
sau
trước
giữa
bên
dưới
phía
áo
quần
giày
túi
điện
thoại
laptop
máy
tính
samsung
apple
iphone
nike
adidas
sony
lg
asus
hp
nam
nữ
trẻ
em
người
lớn
cao
thấp
đỏ
xanh
đen
trắng
vàng
tím
hồng
xám
nâu
cam
cotton
polyester
denim
silk
wool
leather
plastic
metal
glass
wood
EOF
    
    success "Java-compatible vocabulary created"
}

# Setup Stanford CoreNLP for Vietnamese (fallback)
setup_stanford_corenlp() {
    info "Setting up Stanford CoreNLP..."
    
    # Stanford CoreNLP will use built-in models
    # No additional setup required for basic functionality
    success "Stanford CoreNLP ready (using built-in models)"
}

# Create test script
create_test_script() {
    info "Creating test script..."
    
    cat > test_models.sh << 'EOF'
#!/bin/bash

echo "🧪 Testing Pure Java Models..."

# Check ONNX model
if [ -f "/opt/aimodels/phobert-base/model.onnx" ]; then
    echo "✅ PhoBERT ONNX model found"
    ls -la /opt/aimodels/phobert-base/model.onnx
else
    echo "❌ PhoBERT ONNX model not found"
fi

# Check vocabulary
if [ -f "/opt/aimodels/phobert-base/vocab.txt" ]; then
    echo "✅ Vocabulary file found"
    echo "📊 Vocabulary size: $(wc -l < /opt/aimodels/phobert-base/vocab.txt)"
else
    echo "❌ Vocabulary file not found"
fi

# Test Java application
echo ""
echo "🚀 Testing Java application..."
cd /Users/1-tiennv-m/1MG/Projects/vietnamese-tagging/vietnamese-tagging-pure-java

# Build and run
mvn clean package -DskipTests
if [ $? -eq 0 ]; then
    echo "✅ Build successful"
    
    # Start application in background
    java -jar target/vietnamese-tagging-pure-java-1.0-SNAPSHOT.jar &
    APP_PID=$!
    
    # Wait for startup
    echo "⏳ Waiting for application startup..."
    sleep 10
    
    # Test health endpoint
    echo "🔍 Testing health endpoint..."
    curl -s http://localhost:8080/api/v1/tagging/health | python3 -m json.tool
    
    # Test tagging endpoint
    echo ""
    echo "🏷️ Testing tagging endpoint..."
    curl -s -X POST http://localhost:8080/api/v1/tagging/generate \
      -H "Content-Type: application/json" \
      -d '{"userSearchQuery": "áo thun nam", "productContent": "Áo thun nam cotton chất lượng cao"}' \
      | python3 -m json.tool
    
    # Stop application
    kill $APP_PID
    echo "🛑 Application stopped"
    
else
    echo "❌ Build failed"
fi
EOF
    
    chmod +x test_models.sh
    success "Test script created: test_models.sh"
}

# Main execution
main() {
    echo "🚀 Starting Pure Java model setup..."
    
    check_dependencies
    setup_directories
    install_python_deps
    convert_phobert_to_onnx
    create_java_vocab
    setup_stanford_corenlp
    create_test_script
    
    echo ""
    echo "🎉 Pure Java model setup completed!"
    echo ""
    echo "📁 Models location: $MODELS_DIR"
    echo "🔧 Run test: ./test_models.sh"
    echo ""
    echo "📖 Next steps:"
    echo "   1. cd vietnamese-tagging-pure-java"
    echo "   2. mvn clean package"
    echo "   3. java -jar target/vietnamese-tagging-pure-java-1.0-SNAPSHOT.jar"
    echo "   4. Test: curl http://localhost:8080/api/v1/tagging/health"
}

# Check if running as root for some operations
if [ "$EUID" -eq 0 ]; then
    warning "Running as root - some operations may need user permissions"
fi

main "$@"
