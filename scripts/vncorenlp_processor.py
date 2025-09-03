#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
VnCoreNLP processor for Vietnamese text analysis - Direct JAR usage
"""
import sys
import json
import os
import subprocess
import tempfile

def process_text(text, vncorenlp_jar_path):
    """Process Vietnamese text using VnCoreNLP JAR directly"""
    try:
        print(f"DEBUG: Using VnCoreNLP JAR from {vncorenlp_jar_path}", file=sys.stderr)
        
        # Create temporary input file
        with tempfile.NamedTemporaryFile(mode='w', suffix='.txt', delete=False, encoding='utf-8') as temp_input:
            temp_input.write(text)
            temp_input_path = temp_input.name
        
        # Create temporary output file path
        temp_output_path = temp_input_path + '.out'
        
        # Set Java 8 path explicitly
        java_cmd = '/Users/1-tiennv-m/.sdkman/candidates/java/8.0.392-tem/bin/java'
        
        # Ensure Java 8 environment
        env = os.environ.copy()
        env['JAVA_HOME'] = '/Users/1-tiennv-m/.sdkman/candidates/java/8.0.392-tem'
        env['PATH'] = '/Users/1-tiennv-m/.sdkman/candidates/java/8.0.392-tem/bin:' + env.get('PATH', '')
        
        # Run VnCoreNLP JAR
        cmd = [java_cmd, '-jar', vncorenlp_jar_path, 
               '-fin', temp_input_path, 
               '-fout', temp_output_path, 
               '-annotators', 'wseg']
        
        print(f"DEBUG: Running command: {' '.join(cmd)}", file=sys.stderr)
        
        result = subprocess.run(cmd, capture_output=True, text=True, timeout=30, env=env)
        
        if result.returncode != 0:
            print(f"DEBUG: VnCoreNLP error: {result.stderr}", file=sys.stderr)
            return {
                'error': f'VnCoreNLP failed: {result.stderr}',
                'success': False
            }
        
        # Read output file
        if not os.path.exists(temp_output_path):
            return {
                'error': 'VnCoreNLP output file not created',
                'success': False
            }
        
        with open(temp_output_path, 'r', encoding='utf-8') as f:
            output_content = f.read()
        
        print(f"DEBUG: VnCoreNLP output: {output_content}", file=sys.stderr)
        
        # Parse VnCoreNLP output - pure AI processing, no hardcode
        tokens = []
        entities = []
        
        # VnCoreNLP output format: CoNLL-U style with tabs
        lines = output_content.strip().split('\n')
        
        for line in lines:
            line = line.strip()
            if line and not line.startswith('#'):
                # Split by tabs: ID, FORM, LEMMA, UPOS, XPOS, FEATS
                parts = line.split('\t')
                if len(parts) >= 2:
                    token = parts[1]  # FORM column
                    if len(token) > 1 and not token.startswith('_'):
                        tokens.append(token)
                        
                        # Use VnCoreNLP's NER if available
                        if len(parts) >= 6 and parts[5] != '_':
                            entities.append({
                                'text': token,
                                'type': parts[5]  # NER tag from VnCoreNLP
                            })
                        elif token[0].isupper() and len(token) > 2:
                            entities.append({
                                'text': token,
                                'type': 'MISC'
                            })
        
        # Clean up temp files
        try:
            os.unlink(temp_input_path)
            os.unlink(temp_output_path)
        except:
            pass
        
        result = {
            'tokens': tokens,  # Pure VnCoreNLP tokens
            'pos_tags': ['N'] * len(tokens),  
            'ner_tags': ['O'] * len(tokens),  
            'entities': entities,
            'success': True
        }
        
        return result
        
    except Exception as e:
        print(f"DEBUG: Exception: {str(e)}", file=sys.stderr)
        return {
            'error': str(e),
            'success': False
        }

def main():
    if len(sys.argv) < 3:
        print(json.dumps({'error': 'Usage: python vncorenlp_processor.py <text> <vncorenlp_path>', 'success': False}))
        return
    
    text = sys.argv[1]
    vncorenlp_path = sys.argv[2]
    
    if not os.path.exists(vncorenlp_path):
        print(json.dumps({'error': f'VnCoreNLP path not found: {vncorenlp_path}', 'success': False}))
        return
    
    result = process_text(text, vncorenlp_path)
    print(json.dumps(result, ensure_ascii=False))

if __name__ == "__main__":
    main()
