#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Optimized VnCoreNLP processor using file-based approach
"""
import sys
import json
import os
import subprocess
import tempfile

def process_with_vncorenlp_jar(text, jar_path):
    """Process text using VnCoreNLP JAR file directly"""
    try:
        # Create temp files
        with tempfile.NamedTemporaryFile(mode='w', encoding='utf-8', delete=False, suffix='.txt') as input_file:
            input_file.write(text)
            input_path = input_file.name
        
        with tempfile.NamedTemporaryFile(mode='w', delete=False, suffix='.txt') as output_file:
            output_path = output_file.name
        
        # Run VnCoreNLP as command line tool
        cmd = [
            'java', '-Xmx1g', '-jar', jar_path,
            '-file', input_path,
            '-output', output_path,
            '-annotators', 'wseg'
        ]
        
        # Run command with timeout
        result = subprocess.run(cmd, capture_output=True, text=True, timeout=45)
        
        if result.returncode == 0 and os.path.exists(output_path):
            # Read output
            with open(output_path, 'r', encoding='utf-8') as f:
                output_content = f.read()
            
            # Parse output - VnCoreNLP outputs segmented text
            tokens = []
            for line in output_content.strip().split('\n'):
                if line.strip():
                    # Split by whitespace to get tokens
                    line_tokens = line.strip().split()
                    tokens.extend([t for t in line_tokens if len(t) > 1])
            
            # Simple entity extraction (capitalized words)
            entities = []
            for token in tokens:
                if token and token[0].isupper() and len(token) > 2:
                    entities.append({
                        'text': token,
                        'type': 'MISC'
                    })
            
            return {
                'tokens': tokens,
                'pos_tags': ['N'] * len(tokens),
                'ner_tags': ['O'] * len(tokens),
                'entities': entities,
                'success': True
            }
        else:
            return {'error': f'VnCoreNLP failed: {result.stderr}', 'success': False}
            
    except subprocess.TimeoutExpired:
        return {'error': 'VnCoreNLP processing timeout', 'success': False}
    except Exception as e:
        return {'error': str(e), 'success': False}
    finally:
        # Cleanup temp files
        try:
            if 'input_path' in locals():
                os.unlink(input_path)
            if 'output_path' in locals():
                os.unlink(output_path)
        except:
            pass

def main():
    if len(sys.argv) < 3:
        print(json.dumps({'error': 'Usage: python optimized_vncorenlp_processor.py <jar_path> <text>', 'success': False}))
        return
    
    jar_path = sys.argv[1]
    text = sys.argv[2]
    
    if not os.path.exists(jar_path):
        print(json.dumps({'error': f'VnCoreNLP JAR not found: {jar_path}', 'success': False}))
        return
    
    result = process_with_vncorenlp_jar(text, jar_path)
    print(json.dumps(result, ensure_ascii=False))

if __name__ == "__main__":
    main()
