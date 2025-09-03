#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
PhoBERT processor for Vietnamese semantic analysis
"""
import sys
import json
import os
import torch
from transformers import AutoModel, AutoTokenizer
import numpy as np
from sklearn.metrics.pairwise import cosine_similarity

def load_phobert(model_path):
    """Load PhoBERT model and tokenizer"""
    try:
        # Force CPU-only mode to avoid GPU issues
        import os
        os.environ['CUDA_VISIBLE_DEVICES'] = ''
        
        # Extract directory from model path (tokenizer is in same directory)
        if model_path.endswith('.bin'):
            model_dir = os.path.dirname(model_path)
        else:
            model_dir = model_path
            
        tokenizer = AutoTokenizer.from_pretrained(model_dir)
        
        # Try to load model with safetensors first
        try:
            model = AutoModel.from_pretrained(model_dir, use_safetensors=True)
        except:
            model = AutoModel.from_pretrained(model_dir, use_safetensors=False)
        
        # Ensure model is in eval mode and on CPU
        model.eval()
        model = model.cpu()
        
        return model, tokenizer, True
    except Exception as e:
        print(f"Error loading PhoBERT: {e}", file=sys.stderr)
        return None, None, False

def get_sentence_embedding(text, model, tokenizer, max_length=128):
    """Get sentence embedding using PhoBERT"""
    try:
        # Tokenize with shorter max length for speed
        inputs = tokenizer(text, return_tensors='pt', truncation=True, 
                          padding=True, max_length=max_length)
        
        # Get embeddings on CPU
        with torch.no_grad():
            outputs = model(**inputs)
            # Use [CLS] token embedding (first token)
            embeddings = outputs.last_hidden_state[:, 0, :]  # CLS token
            
        return embeddings.cpu().numpy()
    except Exception as e:
        print(f"Error getting embedding: {e}", file=sys.stderr)
        return None

def extract_semantic_tags(text, model, tokenizer):
    """Extract semantic tags using PhoBERT with improved subword handling"""
    try:
        # Get full sentence embedding for context
        sentence_emb = get_sentence_embedding(text, model, tokenizer)
        if sentence_emb is None:
            return []
        
        # First pass: Get raw tokens without offset mapping
        inputs = tokenizer(text, return_tensors='pt', truncation=True, 
                          padding=True, max_length=128)
        
        tokens = tokenizer.convert_ids_to_tokens(inputs['input_ids'][0])
        
        # Reconstruct complete words from subword tokens
        complete_words = []
        current_word = ""
        
        for i, token in enumerate(tokens):
            # Skip special tokens
            if token in ['[CLS]', '[SEP]', '[PAD]', '<s>', '</s>', '<unk>']:
                continue
                
            # Handle PhoBERT subword tokens
            if token.startswith('@@'):
                # This is a continuation of previous word
                current_word += token[2:]  # Remove @@
            elif token.endswith('@@'):
                # This starts a word that continues in next token
                if current_word:
                    # Finish previous word
                    if len(current_word) > 1:
                        complete_words.append(current_word)
                current_word = token[:-2]  # Remove trailing @@
            else:
                # This is a complete word or starts a new word
                if current_word:
                    # Finish previous word
                    if len(current_word) > 1:
                        complete_words.append(current_word)
                
                current_word = token.replace('_', ' ').strip()
                # If this token doesn't end with @@, it's complete
                if not token.endswith('@@'):
                    if len(current_word) > 1:
                        complete_words.append(current_word)
                    current_word = ""
        
        # Add the last word if any
        if current_word and len(current_word) > 1:
            complete_words.append(current_word)
        
        # Filter and score words based on semantic relevance
        semantic_tags = []
        seen = set()
        
        for word in complete_words:
            word_lower = word.lower()
            
            # Skip meaningless fragments and short words
            if (len(word) < 2 or 
                word_lower in seen or
                word.endswith('.') or
                word.endswith('@@') or
                word.startswith('@@') or
                len(word.strip()) < 2 or
                (word.isdigit() and len(word) < 3)):
                continue
            
            # Quality filters for meaningful terms
            is_meaningful = (
                # Has letters
                any(c.isalpha() for c in word) and
                # Not just punctuation fragments
                not all(c in '.,!?;:()[]{}' for c in word) and
                # Not too short or fragmented
                len(word.replace(' ', '').replace('_', '')) > 1 and
                # Contains meaningful content
                (word[0].isupper() or len(word) > 3 or any(char.isdigit() for char in word))
            )
            
            if is_meaningful:
                try:
                    # Calculate semantic relevance using word embedding
                    word_emb = get_sentence_embedding(word, model, tokenizer, max_length=32)
                    if word_emb is not None and sentence_emb is not None:
                        similarity = cosine_similarity(sentence_emb, word_emb)[0][0]
                        # Use lower threshold but with better filtering
                        if similarity > 0.25:
                            semantic_tags.append(word)
                            seen.add(word_lower)
                    else:
                        # Fallback for important-looking terms
                        if (word[0].isupper() and len(word) > 2) or any(char.isdigit() for char in word):
                            semantic_tags.append(word)
                            seen.add(word_lower)
                except:
                    # Final fallback for brand names, model numbers
                    if (word[0].isupper() and len(word) > 2) or any(char.isdigit() for char in word):
                        semantic_tags.append(word)
                        seen.add(word_lower)
        
        return semantic_tags[:15]  # Limit to top 15 most relevant tags
        
    except Exception as e:
        print(f"Error extracting semantic tags: {e}", file=sys.stderr)
        # Fallback to simple word extraction from original text
        words = text.split()
        simple_tags = []
        for word in words:
            cleaned = word.strip('.,!?;:()[]{}').replace('_', ' ')
            if len(cleaned) > 2 and any(c.isalpha() for c in cleaned):
                simple_tags.append(cleaned)
        return simple_tags[:10]

def calculate_similarity(text1, text2, model, tokenizer):
    """Calculate semantic similarity between two texts"""
    try:
        emb1 = get_sentence_embedding(text1, model, tokenizer)
        emb2 = get_sentence_embedding(text2, model, tokenizer)
        
        if emb1 is None or emb2 is None:
            return 0.0
            
        similarity = cosine_similarity(emb1, emb2)[0][0]
        return float(similarity)
        
    except Exception as e:
        print(f"Error calculating similarity: {e}", file=sys.stderr)
        return 0.0

def main():
    if len(sys.argv) < 4:
        print(json.dumps({
            'error': 'Usage: python phobert_processor.py <model_path> <operation> <text> [text2]', 
            'success': False
        }))
        return
    
    model_path = sys.argv[1]
    operation = sys.argv[2]
    text = sys.argv[3]
    
    if not os.path.exists(model_path):
        print(json.dumps({
            'error': f'PhoBERT model path not found: {model_path}', 
            'success': False
        }))
        return
    
    # Load model
    model, tokenizer, success = load_phobert(model_path)
    if not success:
        print(json.dumps({
            'error': 'Failed to load PhoBERT model', 
            'success': False
        }))
        return
    
    try:
        if operation == 'extract_tags':
            tags = extract_semantic_tags(text, model, tokenizer)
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
                similarity = calculate_similarity(text, text2, model, tokenizer)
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
