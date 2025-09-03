#!/bin/bash

# Vietnamese Tagging Service - Post-Deployment Verification Script
# Run this script after deployment to verify everything is working

set -e

echo "🔍 Vietnamese Tagging Service - Post-Deployment Verification"
echo "=========================================================="

# Configuration
SERVICE_URL="http://localhost"
API_URL="$SERVICE_URL/api"
TIMEOUT=60

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Helper functions
success() {
    echo -e "${GREEN}✅ $1${NC}"
}

warning() {
    echo -e "${YELLOW}⚠️  $1${NC}"
}

error() {
    echo -e "${RED}❌ $1${NC}"
}

info() {
    echo -e "ℹ️  $1"
}

# Test functions
test_service_status() {
    echo ""
    info "Testing systemd service status..."
    
    if systemctl is-active --quiet vietnamese-tagging; then
        success "Vietnamese Tagging Service is running"
    else
        error "Vietnamese Tagging Service is not running"
        echo "Run: sudo systemctl status vietnamese-tagging"
        return 1
    fi
}

test_nginx_status() {
    echo ""
    info "Testing Nginx status..."
    
    if systemctl is-active --quiet nginx; then
        success "Nginx is running"
    else
        error "Nginx is not running"
        echo "Run: sudo systemctl status nginx"
        return 1
    fi
}

test_health_endpoint() {
    echo ""
    info "Testing health endpoint..."
    
    response=$(curl -s -w "%{http_code}" -o /tmp/health_response "$SERVICE_URL/health" --max-time 10)
    http_code="${response: -3}"
    
    if [ "$http_code" = "200" ]; then
        success "Health endpoint is accessible"
        health_data=$(cat /tmp/health_response)
        echo "Response: $health_data"
    else
        error "Health endpoint failed (HTTP $http_code)"
        return 1
    fi
}

test_api_health() {
    echo ""
    info "Testing API health endpoint..."
    
    response=$(curl -s -w "%{http_code}" -o /tmp/api_health_response "$API_URL/v1/tagging/health" --max-time 10)
    http_code="${response: -3}"
    
    if [ "$http_code" = "200" ]; then
        success "API health endpoint is working"
        api_health_data=$(cat /tmp/api_health_response)
        echo "Response: $api_health_data"
    else
        error "API health endpoint failed (HTTP $http_code)"
        return 1
    fi
}

test_single_tagging() {
    echo ""
    info "Testing single product tagging..."
    
    payload='{"userSearchQuery": "áo thun nam", "productContent": "Áo thun nam cotton phù hợp mùa hè, chất liệu mềm mại, nhiều màu sắc"}'
    
    response=$(curl -s -w "%{http_code}" -o /tmp/single_response \
        -X POST "$API_URL/v1/tagging/generate" \
        -H "Content-Type: application/json" \
        -d "$payload" \
        --max-time $TIMEOUT)
    
    http_code="${response: -3}"
    
    if [ "$http_code" = "200" ]; then
        success "Single tagging API is working"
        
        # Parse response and check for tags
        if command -v jq >/dev/null 2>&1; then
            tag_count=$(jq '.explicitTags | length' /tmp/single_response 2>/dev/null || echo "0")
            processing_time=$(jq '.metadata.processingTimeMs' /tmp/single_response 2>/dev/null || echo "unknown")
            
            if [ "$tag_count" -gt 0 ]; then
                success "AI models generated $tag_count tags in ${processing_time}ms"
                echo "Sample tags: $(jq -r '.explicitTags[0:5] | join(", ")' /tmp/single_response 2>/dev/null)"
            else
                warning "No tags generated - check AI models"
            fi
        else
            info "Install 'jq' for detailed response analysis"
        fi
    else
        error "Single tagging API failed (HTTP $http_code)"
        echo "Response: $(cat /tmp/single_response)"
        return 1
    fi
}

test_bulk_tagging() {
    echo ""
    info "Testing bulk tagging..."
    
    payload='{
        "requests": {
            "product1": {
                "userSearchQuery": "điện thoại Samsung",
                "productContent": "Điện thoại Samsung Galaxy S23 với camera chất lượng cao"
            },
            "product2": {
                "userSearchQuery": "laptop gaming",
                "productContent": "Laptop ASUS ROG với CPU AMD Ryzen 7"
            }
        }
    }'
    
    response=$(curl -s -w "%{http_code}" -o /tmp/bulk_response \
        -X POST "$API_URL/v1/tagging/bulk" \
        -H "Content-Type: application/json" \
        -d "$payload" \
        --max-time $((TIMEOUT * 2)))
    
    http_code="${response: -3}"
    
    if [ "$http_code" = "200" ]; then
        success "Bulk tagging API is working"
        
        if command -v jq >/dev/null 2>&1; then
            product1_tags=$(jq -r '.product1.explicitTags | length' /tmp/bulk_response 2>/dev/null || echo "0")
            product2_tags=$(jq -r '.product2.explicitTags | length' /tmp/bulk_response 2>/dev/null || echo "0")
            
            if [ "$product1_tags" -gt 0 ] && [ "$product2_tags" -gt 0 ]; then
                success "Both products processed successfully ($product1_tags + $product2_tags tags)"
            else
                warning "Some products may not have generated tags"
            fi
        fi
    else
        error "Bulk tagging API failed (HTTP $http_code)"
        echo "Response: $(cat /tmp/bulk_response)"
        return 1
    fi
}

test_performance() {
    echo ""
    info "Testing performance..."
    
    start_time=$(date +%s%3N)
    curl -s -o /dev/null "$API_URL/v1/tagging/health" --max-time 5
    end_time=$(date +%s%3N)
    
    health_latency=$((end_time - start_time))
    
    if [ $health_latency -lt 1000 ]; then
        success "Health endpoint latency: ${health_latency}ms (good)"
    elif [ $health_latency -lt 3000 ]; then
        warning "Health endpoint latency: ${health_latency}ms (acceptable)"
    else
        warning "Health endpoint latency: ${health_latency}ms (slow)"
    fi
}

test_ai_models() {
    echo ""
    info "Testing AI model availability..."
    
    # Check VnCoreNLP
    if [ -f "/opt/aimodels/vncorenlp/VnCoreNLP-1.1.1.jar" ]; then
        success "VnCoreNLP JAR found"
    else
        error "VnCoreNLP JAR not found at /opt/aimodels/vncorenlp/"
        return 1
    fi
    
    # Check PhoBERT
    if [ -f "/opt/aimodels/phobert-base/pytorch_model.bin" ]; then
        success "PhoBERT model found"
    else
        error "PhoBERT model not found at /opt/aimodels/phobert-base/"
        return 1
    fi
    
    # Check model permissions
    if [ -r "/opt/aimodels/vncorenlp/VnCoreNLP-1.1.1.jar" ]; then
        success "VnCoreNLP is readable"
    else
        warning "VnCoreNLP permission issues - check ownership"
    fi
}

test_logs() {
    echo ""
    info "Testing log files..."
    
    log_dir="/opt/vietnamese-tagging-service/logs"
    
    if [ -d "$log_dir" ]; then
        success "Log directory exists"
        
        if [ -f "$log_dir/app.log" ]; then
            log_size=$(stat -f%z "$log_dir/app.log" 2>/dev/null || stat -c%s "$log_dir/app.log" 2>/dev/null || echo "0")
            if [ "$log_size" -gt 0 ]; then
                success "Application logs are being written"
            else
                warning "Application log file is empty"
            fi
        else
            warning "Application log file not found"
        fi
    else
        error "Log directory not found"
        return 1
    fi
}

test_disk_space() {
    echo ""
    info "Checking disk space..."
    
    available_space=$(df /opt | tail -1 | awk '{print $4}')
    available_gb=$((available_space / 1024 / 1024))
    
    if [ $available_gb -gt 5 ]; then
        success "Available disk space: ${available_gb}GB (sufficient)"
    elif [ $available_gb -gt 2 ]; then
        warning "Available disk space: ${available_gb}GB (low)"
    else
        error "Available disk space: ${available_gb}GB (critically low)"
    fi
}

test_memory() {
    echo ""
    info "Checking memory usage..."
    
    if command -v free >/dev/null 2>&1; then
        total_mem=$(free -m | awk 'NR==2{print $2}')
        used_mem=$(free -m | awk 'NR==2{print $3}')
        available_mem=$(free -m | awk 'NR==2{print $7}')
        
        if [ $available_mem -gt 2048 ]; then
            success "Available memory: ${available_mem}MB (sufficient)"
        elif [ $available_mem -gt 1024 ]; then
            warning "Available memory: ${available_mem}MB (low)"
        else
            error "Available memory: ${available_mem}MB (critically low)"
        fi
    else
        warning "Cannot check memory usage"
    fi
}

generate_report() {
    echo ""
    echo "📊 DEPLOYMENT VERIFICATION REPORT"
    echo "================================"
    echo "Date: $(date)"
    echo "Server: $(hostname)"
    echo "Service URL: $SERVICE_URL"
    echo "API URL: $API_URL"
    echo ""
    
    if [ $total_tests -eq $passed_tests ]; then
        echo -e "${GREEN}🎉 ALL TESTS PASSED ($passed_tests/$total_tests)${NC}"
        echo ""
        echo "✅ Vietnamese Tagging Service is ready for production!"
        echo ""
        echo "📖 Next steps:"
        echo "   - Update DNS to point to this server"
        echo "   - Configure SSL certificates if needed"
        echo "   - Set up monitoring and alerting"
        echo "   - Provide API documentation to clients"
        echo ""
        echo "📞 Support information:"
        echo "   Health: $SERVICE_URL/health"
        echo "   Logs:   tail -f /opt/vietnamese-tagging-service/logs/app.log"
        echo "   Status: systemctl status vietnamese-tagging"
        
    else
        echo -e "${RED}❌ SOME TESTS FAILED ($passed_tests/$total_tests passed)${NC}"
        echo ""
        echo "🔧 Issues found - please fix before production use:"
        echo "   - Check failed tests above"
        echo "   - Review deployment guide: DEPLOY.md"
        echo "   - Check service logs: journalctl -u vietnamese-tagging"
        echo ""
        exit 1
    fi
}

# Main execution
main() {
    total_tests=0
    passed_tests=0
    
    # System tests
    echo "🔧 SYSTEM TESTS"
    echo "==============="
    
    if test_service_status; then ((passed_tests++)); fi; ((total_tests++))
    if test_nginx_status; then ((passed_tests++)); fi; ((total_tests++))
    if test_ai_models; then ((passed_tests++)); fi; ((total_tests++))
    if test_logs; then ((passed_tests++)); fi; ((total_tests++))
    
    # Resource tests
    echo ""
    echo "💾 RESOURCE TESTS"
    echo "=================="
    
    if test_disk_space; then ((passed_tests++)); fi; ((total_tests++))
    if test_memory; then ((passed_tests++)); fi; ((total_tests++))
    
    # API tests
    echo ""
    echo "🔌 API TESTS"
    echo "============"
    
    if test_health_endpoint; then ((passed_tests++)); fi; ((total_tests++))
    if test_api_health; then ((passed_tests++)); fi; ((total_tests++))
    if test_single_tagging; then ((passed_tests++)); fi; ((total_tests++))
    if test_bulk_tagging; then ((passed_tests++)); fi; ((total_tests++))
    
    # Performance tests
    echo ""
    echo "⚡ PERFORMANCE TESTS"
    echo "==================="
    
    if test_performance; then ((passed_tests++)); fi; ((total_tests++))
    
    # Generate final report
    generate_report
    
    # Cleanup temp files
    rm -f /tmp/health_response /tmp/api_health_response /tmp/single_response /tmp/bulk_response
}

# Check if running as root for some tests
if [ "$EUID" -ne 0 ]; then
    warning "Some tests require root privileges. Run with sudo for complete verification."
    echo ""
fi

# Run main function
main
