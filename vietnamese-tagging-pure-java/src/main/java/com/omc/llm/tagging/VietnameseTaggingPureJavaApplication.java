package com.omc.llm.tagging;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

/**
 * Pure Java Vietnamese Tagging Service
 * Using ONNX Runtime for PhoBERT and Stanford CoreNLP for Vietnamese NLP
 * No Python dependencies required!
 */
@SpringBootApplication
@EnableCaching
public class VietnameseTaggingPureJavaApplication {

    public static void main(String[] args) {
        System.out.println("🚀 Starting Vietnamese Tagging Service - Pure Java Edition");
        System.out.println("✅ Using ONNX Runtime + Stanford CoreNLP");
        System.out.println("❌ No Python dependencies!");
        
        SpringApplication.run(VietnameseTaggingPureJavaApplication.class, args);
    }
}
