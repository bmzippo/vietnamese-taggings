#!/bin/bash

echo "=== Installing Vietnamese AI Models ==="

# Create models directory
mkdir -p models

echo "1. Installing Python dependencies..."
pip3 install vncorenlp torch transformers

echo "2. Downloading VnCoreNLP models..."
if [ ! -d "models/vncorenlp" ]; then
    mkdir -p models/vncorenlp
    echo "Downloading VnCoreNLP JAR and models..."
    # Download VnCoreNLP
    wget -O models/vncorenlp/VnCoreNLP-1.1.1.jar https://github.com/vncorenlp/VnCoreNLP/releases/download/v1.1.1/VnCoreNLP-1.1.1.jar
    wget -O models/vncorenlp/models.zip https://github.com/vncorenlp/VnCoreNLP/releases/download/v1.1.1/models.zip
    cd models/vncorenlp && unzip models.zip && cd ../..
    echo "VnCoreNLP models downloaded to models/vncorenlp/"
else
    echo "VnCoreNLP models already exist"
fi

echo "3. Downloading PhoBERT models..."
if [ ! -d "models/phobert" ]; then
    mkdir -p models/phobert
    echo "Downloading PhoBERT from Hugging Face..."
    # Use transformers to download PhoBERT
    python3 -c "
from transformers import AutoModel, AutoTokenizer
import os

model_name = 'vinai/phobert-base'
save_path = './models/phobert'

print(f'Downloading {model_name}...')
tokenizer = AutoTokenizer.from_pretrained(model_name)
model = AutoModel.from_pretrained(model_name)

print(f'Saving to {save_path}...')
tokenizer.save_pretrained(save_path)
model.save_pretrained(save_path)

print('PhoBERT downloaded successfully!')
"
else
    echo "PhoBERT models already exist"
fi

echo "4. Testing models..."
echo "Testing VnCoreNLP..."
python3 -c "
try:
    import vncorenlp
    print('✓ VnCoreNLP Python package OK')
except ImportError:
    print('✗ VnCoreNLP not found - run: pip install vncorenlp')
"

echo "Testing PhoBERT..."
python3 -c "
try:
    import torch
    from transformers import AutoModel, AutoTokenizer
    print('✓ PyTorch and Transformers OK')
    
    # Test loading PhoBERT
    tokenizer = AutoTokenizer.from_pretrained('./models/phobert')
    model = AutoModel.from_pretrained('./models/phobert')
    print('✓ PhoBERT models loaded successfully')
except Exception as e:
    print(f'✗ Error: {e}')
"

echo "=== Installation Complete ==="
echo "Make sure to set these environment variables:"
echo "export VNCORENLP_MODEL_PATH=$(pwd)/models/vncorenlp"
echo "export PHOBERT_MODEL_PATH=$(pwd)/models/phobert"
