#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Lightweight PhoBERT processor for Vietnamese semantic analysis
"""
import sys
import json
import re

def simple_vietnamese_semantic_tags(text):
    """Extract semantic tags using lightweight approach"""
    # Convert to lowercase for processing
    text = text.lower()
    
    # Vietnamese word extraction with better patterns
    words = re.findall(r'[a-zA-Zàáảãạăắằẳẵặâấầẩẫậèéẻẽẹêếềểễệìíỉĩịòóỏõọôốồổỗộơớờởỡợùúủũụưứừửữựỳýỷỹỵđ]+', text)
    
    # Filter meaningful words (length > 1, not common stopwords)
    stopwords = {'và', 'của', 'với', 'tôi', 'bạn', 'anh', 'chị', 'em', 'là', 'có', 'không', 'được', 'sẽ', 'đã', 'trong', 'trên', 'dưới', 'ngoài'}
    
    semantic_tags = []
    for word in words:
        if len(word) > 1 and word not in stopwords:
            semantic_tags.append(word)
    
    # Remove duplicates while preserving order
    seen = set()
    unique_tags = []
    for tag in semantic_tags:
        if tag not in seen:
            seen.add(tag)
            unique_tags.append(tag)
    
    return unique_tags[:20]  # Limit to 20 tags

def calculate_word_similarity(text1, text2):
    """Calculate simple word-based similarity"""
    if not text1 or not text2:
        return 0.0
    
    words1 = set(re.findall(r'[a-zA-Zàáảãạăắằẳẵặâấầẩẫậèéẻẽẹêếềểễệìíỉĩịòóỏõọôốồổỗộơớờởỡợùúủũụưứừửữựỳýỷỹỵđ]+', text1.lower()))
    words2 = set(re.findall(r'[a-zA-Zàáảãạăắằẳẵặâấầẩẫậèéẻẽẹêếềểễệìíỉĩịòóỏõọôốồổỗộơớờởỡợùúủũụưứừửữựỳýỷỹỵđ]+', text2.lower()))
    
    if not words1 or not words2:
        return 0.0
    
    intersection = words1.intersection(words2)
    union = words1.union(words2)
    
    return len(intersection) / len(union) if union else 0.0

def main():
    if len(sys.argv) < 4:
        print(json.dumps({
            'error': 'Usage: python simple_phobert_processor.py <model_path> <operation> <text> [text2]', 
            'success': False
        }))
        return
    
    # Ignore model_path (dummy parameter)
    operation = sys.argv[2]
    text = sys.argv[3]
    
    try:
        if operation == 'extract_tags':
            tags = simple_vietnamese_semantic_tags(text)
            result = {
                'semantic_tags': tags,
                'success': True
            }
        elif operation == 'similarity':
            if len(sys.argv) < 5:
                result = {
                    'error': 'Similarity operation requires two texts',
                    'success': False
                }
            else:
                text2 = sys.argv[4]
                similarity = calculate_word_similarity(text, text2)
                result = {
                    'similarity': similarity,
                    'success': True
                }
        else:
            result = {
                'error': f'Unknown operation: {operation}',
                'success': False
            }
            
        print(json.dumps(result, ensure_ascii=False))
        
    except Exception as e:
        print(json.dumps({
            'error': f'Processing error: {str(e)}',
            'success': False
        }))

if __name__ == "__main__":
    main()
