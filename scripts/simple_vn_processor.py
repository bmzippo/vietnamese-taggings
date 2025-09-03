#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Lightweight Vietnamese text processor without VnCoreNLP server
"""
import sys
import json
import re

def simple_vietnamese_tokenize(text):
    """Simple Vietnamese word tokenization"""
    # Basic Vietnamese word patterns
    text = text.lower()
    
    # Split by whitespace and punctuation
    words = re.findall(r'[a-zA-Zàáảãạăắằẳẵặâấầẩẫậèéẻẽẹêếềểễệìíỉĩịòóỏõọôốồổỗộơớờởỡợùúủũụưứừửữựỳýỷỹỵđ]+', text)
    
    # Filter meaningful words
    meaningful_words = [w for w in words if len(w) > 1]
    
    return meaningful_words

def extract_vietnamese_entities(text):
    """Extract potential Vietnamese named entities"""
    entities = []
    
    # Common Vietnamese entity patterns
    patterns = [
        r'[A-Z][a-zA-Zàáảãạăắằẳẵặâấầẩẫậèéẻẽẹêếềểễệìíỉĩịòóỏõọôốồổỗộơớờởỡợùúủũụưứừửữựỳýỷỹỵđ\s]+',  # Proper names
        r'\b(?:Samsung|Apple|iPhone|Galaxy|Xiaomi|Oppo|Vivo|Nokia)\b',  # Brand names
        r'\b(?:Hà Nội|TP HCM|Đà Nẵng|Hải Phòng|Cần Thơ)\b',  # Cities
    ]
    
    for pattern in patterns:
        matches = re.findall(pattern, text, re.IGNORECASE)
        entities.extend(matches)
    
    return [e.strip() for e in entities if len(e.strip()) > 1]

def main():
    if len(sys.argv) < 3:
        print(json.dumps({'error': 'Usage: python simple_vn_processor.py <dummy_path> <text>', 'success': False}))
        return
    
    # Ignore the model path (dummy parameter)
    text = sys.argv[2]
    
    try:
        # Simple tokenization
        tokens = simple_vietnamese_tokenize(text)
        
        # Simple entity extraction
        entities = extract_vietnamese_entities(text)
        entity_objects = [{'text': e, 'type': 'MISC'} for e in entities]
        
        result = {
            'tokens': tokens,
            'pos_tags': ['N'] * len(tokens),  # Dummy POS tags
            'ner_tags': ['O'] * len(tokens),  # Dummy NER tags
            'entities': entity_objects,
            'success': True
        }
        
        print(json.dumps(result, ensure_ascii=False))
        
    except Exception as e:
        print(json.dumps({'error': str(e), 'success': False}))

if __name__ == "__main__":
    main()
