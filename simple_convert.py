#!/usr/bin/env python3
"""
Simple PhoBERT to ONNX converter
"""
try:
    import torch
    print("✅ PyTorch imported successfully")
except ImportError:
    print("❌ PyTorch not found")
    exit(1)

try:
    from transformers import AutoModel, AutoTokenizer
    print("✅ Transformers imported successfully")
except ImportError:
    print("❌ Transformers not found")
    exit(1)

import os

def main():
    print("🚀 Starting PhoBERT download and conversion...")
    
    # Paths
    model_dir = "/Users/1-tiennv-m/1MG/AIModel/phobert-base"
    onnx_path = "/Users/1-tiennv-m/1MG/AIModel/phobert-base.onnx"
    
    # Create directories
    os.makedirs(model_dir, exist_ok=True)
    os.makedirs(os.path.dirname(onnx_path), exist_ok=True)
    
    print("📥 Downloading PhoBERT from Hugging Face...")
    
    # Download model
    model = AutoModel.from_pretrained("vinai/phobert-base")
    tokenizer = AutoTokenizer.from_pretrained("vinai/phobert-base")
    
    print("💾 Saving model locally...")
    model.save_pretrained(model_dir)
    tokenizer.save_pretrained(model_dir)
    
    print("🔄 Converting to ONNX...")
    model.eval()
    
    # Create dummy input
    dummy_input = torch.randint(0, 1000, (1, 128))
    
    # Convert to ONNX
    torch.onnx.export(
        model,
        dummy_input,
        onnx_path,
        export_params=True,
        opset_version=11,
        do_constant_folding=True,
        input_names=['input_ids'],
        output_names=['last_hidden_state'],
        dynamic_axes={
            'input_ids': {0: 'batch_size', 1: 'sequence'},
            'last_hidden_state': {0: 'batch_size', 1: 'sequence'}
        }
    )
    
    # Verify
    if os.path.exists(onnx_path):
        size = os.path.getsize(onnx_path) / (1024 * 1024)
        print(f"✅ ONNX model created: {onnx_path}")
        print(f"📊 File size: {size:.2f} MB")
        
        print(f"✅ Tokenizer saved: {model_dir}")
        print("\n🎉 Conversion completed successfully!")
        print("\n🚀 You can now start your Spring Boot application!")
        return True
    else:
        print("❌ ONNX file not created")
        return False

if __name__ == "__main__":
    main()
