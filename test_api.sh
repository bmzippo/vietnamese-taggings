#!/bin/bash

# Vietnamese Tagging API Test Script
# Chạy các ví dụ CRUD để test API

BASE_URL="http://localhost:8080/api/v1/tagging"

echo "🧪 Testing Vietnamese Tagging API..."
echo "=================================="
echo ""

# Test 1: Health Check
echo "1️⃣ Health Check:"
echo "curl -X GET $BASE_URL/health"
echo "---"
curl -X GET $BASE_URL/health
echo ""
echo ""

# Test 2: Single Product Tagging
echo "2️⃣ Single Product Tagging:"
echo "curl -X POST $BASE_URL/generate ..."
echo "---"
curl -X POST $BASE_URL/generate \
  -H "Content-Type: application/json" \
  -d '{
    "requestId": "test-001",
    "userSearchQuery": "áo thun nam cotton",
    "productContent": "Áo thun nam cổ tròn 100% cotton, chất liệu mềm mại, thoáng mát. Phù hợp cho mùa hè, nhiều màu sắc như đen, trắng, xanh navy.",
    "productCategory": "FASHION",
    "maxTags": 10
  }'
echo ""
echo ""

# Test 3: Electronics Product
echo "3️⃣ Electronics Product:"
echo "curl -X POST $BASE_URL/generate ..."
echo "---"
curl -X POST $BASE_URL/generate \
  -H "Content-Type: application/json" \
  -d '{
    "requestId": "test-002",
    "userSearchQuery": "laptop gaming",
    "productContent": "Laptop gaming ASUS ROG Strix G15, CPU AMD Ryzen 7, RTX 3060, RAM 16GB, SSD 512GB. Thiết kế mạnh mẽ cho game thủ.",
    "productCategory": "ELECTRONICS",
    "maxTags": 12
  }'
echo ""
echo ""

# Test 4: Food Product
echo "4️⃣ Food Product:"
echo "curl -X POST $BASE_URL/generate ..."
echo "---"
curl -X POST $BASE_URL/generate \
  -H "Content-Type: application/json" \
  -d '{
    "requestId": "test-003",
    "userSearchQuery": "bánh kẹo",
    "productContent": "Bánh quy Oreo vị chocolate, crispy cookie với kem vanilla. Hộp 300g, thương hiệu nổi tiếng.",
    "productCategory": "FOOD",
    "maxTags": 8
  }'
echo ""
echo ""

# Test 5: Bulk Testing
echo "5️⃣ Bulk Tagging (2 products):"
echo "curl -X POST $BASE_URL/bulk ..."
echo "---"
curl -X POST $BASE_URL/bulk \
  -H "Content-Type: application/json" \
  -d '{
    "product1": {
      "requestId": "bulk-001",
      "userSearchQuery": "giày thể thao",
      "productContent": "Giày thể thao nam Nike Air Force 1, da thật, đế cao su bền, phong cách street style",
      "productCategory": "FASHION",
      "maxTags": 5
    },
    "product2": {
      "requestId": "bulk-002", 
      "userSearchQuery": "điện thoại samsung",
      "productContent": "Samsung Galaxy S24 Ultra, 256GB, camera 200MP, màn hình 6.8 inch Dynamic AMOLED",
      "productCategory": "ELECTRONICS",
      "maxTags": 8
    }
  }'
echo ""
echo ""

echo "✅ All tests completed!"
echo "🔥 Để chạy từng test riêng lẻ, copy-paste các lệnh curl ở trên"
