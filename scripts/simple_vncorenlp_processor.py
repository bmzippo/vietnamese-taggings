#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Simple VnCoreNLP processor - uses basic NLP without JAR dependency
"""
import sys
import json
import re

def simple_vietnamese_tokenize(text):
    """Simple Vietnamese tokenization without VnCoreNLP JAR"""
    # Basic Vietnamese word segmentation patterns
    text = text.lower().strip()
    
    # Split by spaces and punctuation
    tokens = re.findall(r'\b\w+\b', text)
    
    # Filter meaningful tokens
    meaningful_tokens = []
    for token in tokens:
        if len(token) > 1 and not token.isdigit():
            meaningful_tokens.append(token)
    
    return meaningful_tokens

def extract_entities(tokens):
    """Extract potential entities from tokens"""
    entities = []
    
    # Look for capitalized words or brand names
    brand_patterns = ['samsung', 'apple', 'nike', 'adidas', 'sony', 'lg', 'huawei', 'xiaomi', 'oppo', 'vivo']
    
    for token in tokens:
        # Check if it's a potential brand or entity
        if any(brand in token.lower() for brand in brand_patterns):
            entities.append({
                'text': token,
                'type': 'BRAND'
            })
        elif len(token) > 3 and token[0].isupper():
            entities.append({
                'text': token,
                'type': 'MISC'
            })
    
    return entities

def process_text(text, jar_path=None):
    """Process Vietnamese text with simple tokenization"""
    try:
        tokens = simple_vietnamese_tokenize(text)
        entities = extract_entities(tokens)
        
        # Simple POS tagging (just mark as nouns)
        pos_tags = ['N'] * len(tokens)
        ner_tags = ['O'] * len(tokens)
        
        result = {
            'tokens': tokens,
            'pos_tags': pos_tags,
            'ner_tags': ner_tags,
            'entities': entities,
            'success': True
        }
        
        return result
        
    except Exception as e:
        return {
            'error': str(e),
            'success': False
        }

def main():
    if len(sys.argv) < 2:
        print(json.dumps({'error': 'Usage: python simple_vncorenlp_processor.py <text> [jar_path]', 'success': False}))
        return
    
    text = sys.argv[1]
    jar_path = sys.argv[2] if len(sys.argv) > 2 else None
    
    result = process_text(text, jar_path)
    print(json.dumps(result, ensure_ascii=False))

if __name__ == "__main__":
    main()
