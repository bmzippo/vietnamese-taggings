#!/usr/bin/env python3
"""
Convert PhoBERT PyTorch model to ONNX format
"""
import torch
from transformers import AutoModel, AutoTokenizer
import os

def convert_phobert_to_onnx():
    try:
        print("🚀 Starting PhoBERT conversion to ONNX...")
        
        # Model path
        model_dir = "/Users/1-tiennv-m/1MG/AIModel/phobert-base"
        output_path = "/Users/1-tiennv-m/1MG/AIModel/phobert-base.onnx"
        
        # Check if PyTorch model exists
        pytorch_model_path = os.path.join(model_dir, "pytorch_model.bin")
        if not os.path.exists(pytorch_model_path):
            print(f"❌ PyTorch model not found at: {pytorch_model_path}")
            print("💡 Downloading PhoBERT from Hugging Face...")
            
            # Download model
            model = AutoModel.from_pretrained("vinai/phobert-base")
            tokenizer = AutoTokenizer.from_pretrained("vinai/phobert-base")
            
            # Save locally
            os.makedirs(model_dir, exist_ok=True)
            model.save_pretrained(model_dir)
            tokenizer.save_pretrained(model_dir)
        else:
            print(f"✅ Found PyTorch model at: {pytorch_model_path}")
            # Load from local
            model = AutoModel.from_pretrained(model_dir)
            tokenizer = AutoTokenizer.from_pretrained(model_dir)
        
        # Set model to evaluation mode
        model.eval()
        
        print("🔄 Converting to ONNX format...")
        
        # Create dummy input for ONNX export
        dummy_input = torch.randint(0, 1000, (1, 128))  # batch_size=1, seq_len=128
        
        # Export to ONNX
        torch.onnx.export(
            model,                          # PyTorch model
            dummy_input,                    # Model input
            output_path,                    # Output path
            export_params=True,             # Export parameters
            opset_version=11,               # ONNX opset version
            do_constant_folding=True,       # Optimize constants
            input_names=['input_ids'],      # Input names
            output_names=['last_hidden_state'],  # Output names
            dynamic_axes={                  # Dynamic axes for variable lengths
                'input_ids': {0: 'batch_size', 1: 'sequence'},
                'last_hidden_state': {0: 'batch_size', 1: 'sequence'}
            }
        )
        
        print(f"✅ Successfully converted PhoBERT to ONNX!")
        print(f"📁 ONNX model saved at: {output_path}")
        print(f"📁 Tokenizer available at: {model_dir}")
        
        # Verify file exists and size
        if os.path.exists(output_path):
            file_size = os.path.getsize(output_path) / (1024 * 1024)  # MB
            print(f"📊 ONNX file size: {file_size:.2f} MB")
        
        return True
        
    except Exception as e:
        print(f"❌ Conversion failed: {str(e)}")
        return False

if __name__ == "__main__":
    # Install required packages
    print("📦 Installing required packages...")
    os.system("pip install torch transformers onnx")
    
    # Convert model
    success = convert_phobert_to_onnx()
    
    if success:
        print("\n🎉 Conversion completed successfully!")
        print("\n🚀 You can now run your Spring Boot application:")
        print("mvn spring-boot:run")
    else:
        print("\n❌ Conversion failed. Please check the errors above.")
