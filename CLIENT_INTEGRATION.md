# Vietnamese Tagging Service - Client Integration Guide

## 📡 API Overview

The Vietnamese Tagging Service provides RESTful APIs for extracting semantic tags from Vietnamese text using advanced AI models (VnCoreNLP + PhoBERT).

**Base URL**: `https://your-domain.com/api`

---

## 🔌 Authentication

Currently, the service uses **IP-based rate limiting** (10 requests per minute per IP). For production use, consider implementing API keys.

---

## 📊 API Endpoints

### 1. Health Check
```http
GET /v1/tagging/health
```

**Response:**
```json
{
  "status": "healthy",
  "timestamp": 1756548591099,
  "service": "vietnamese-tagging-service"
}
```

### 2. Single Product Tagging
```http
POST /v1/tagging/generate
Content-Type: application/json

{
  "userSearchQuery": "điện thoại Samsung",
  "productContent": "Điện thoại Samsung Galaxy S23 với camera chất lượng cao, màn hình AMOLED"
}
```

**Response:**
```json
{
  "requestId": "uuid-here",
  "explicitTags": ["samsung", "galaxy", "s23", "camera", "màn_hình", "amoled"],
  "implicitTags": [],
  "contextualTags": [],
  "semanticTags": ["Samsung", "Galaxy", "camera", "AMOLED"],
  "phobertTags": ["Samsung", "Galaxy", "camera", "AMOLED"],
  "vnCoreTags": ["Samsung", "Galaxy", "S23", "camera", "màn_hình", "AMOLED"],
  "relevanceScore": 0.75,
  "confidenceScore": 0.0,
  "tagScores": {},
  "metadata": {
    "processingTimeMs": 12000,
    "usedPhoBERT": true,
    "usedGPT4": false,
    "usedClaude": false,
    "usedVnCore": true,
    "fromCache": false,
    "processingStrategy": "hybrid-tier1",
    "debugInfo": {}
  },
  "createdAt": "2025-08-30T17:10:02.038045"
}
```

### 3. Bulk Tagging
```http
POST /v1/tagging/bulk
Content-Type: application/json

{
  "requests": {
    "product1": {
      "userSearchQuery": "áo thun",
      "productContent": "Áo thun nam cotton chất lượng cao"
    },
    "product2": {
      "userSearchQuery": "giày thể thao",
      "productContent": "Giày Nike Air Force 1 màu trắng"
    }
  }
}
```

**Response:**
```json
{
  "product1": { /* Single tagging response */ },
  "product2": { /* Single tagging response */ }
}
```

---

## 💡 Field Descriptions

| Field | Description |
|-------|-------------|
| `explicitTags` | All tags extracted by AI models (VnCore + PhoBERT) |
| `semanticTags` | High-level semantic tags from PhoBERT |
| `phobertTags` | Tags specifically from PhoBERT model |
| `vnCoreTags` | Tags specifically from VnCoreNLP model |
| `relevanceScore` | Relevance score between query and content (0-1) |
| `processingTimeMs` | Time taken to process the request |
| `fromCache` | Whether result was served from cache |

---

## 🔧 Client Examples

### Python
```python
import requests
import json

class VietnameseTaggingClient:
    def __init__(self, base_url):
        self.base_url = base_url.rstrip('/')
        self.session = requests.Session()
        self.session.headers.update({
            'Content-Type': 'application/json',
            'User-Agent': 'VietnameseTagging-Client/1.0'
        })
    
    def health_check(self):
        """Check if service is healthy"""
        response = self.session.get(f"{self.base_url}/v1/tagging/health")
        return response.json()
    
    def tag_single(self, query, content, timeout=60):
        """Tag a single product"""
        payload = {
            "userSearchQuery": query,
            "productContent": content
        }
        response = self.session.post(
            f"{self.base_url}/v1/tagging/generate",
            json=payload,
            timeout=timeout
        )
        response.raise_for_status()
        return response.json()
    
    def tag_bulk(self, requests_dict, timeout=120):
        """Tag multiple products"""
        payload = {"requests": requests_dict}
        response = self.session.post(
            f"{self.base_url}/v1/tagging/bulk",
            json=payload,
            timeout=timeout
        )
        response.raise_for_status()
        return response.json()

# Usage
client = VietnameseTaggingClient("https://your-domain.com/api")

# Health check
health = client.health_check()
print(f"Service status: {health['status']}")

# Single tagging
result = client.tag_single(
    query="áo thun nam",
    content="Áo thun nam cotton phù hợp mùa hè, chất liệu mềm mại"
)

print("Extracted tags:")
for tag in result['explicitTags']:
    print(f"  - {tag}")

# Bulk tagging
bulk_requests = {
    "shirt": {
        "userSearchQuery": "áo thun",
        "productContent": "Áo thun nam cotton chất lượng cao"
    },
    "phone": {
        "userSearchQuery": "điện thoại",
        "productContent": "iPhone 15 Pro Max 256GB màu titan"
    }
}

bulk_results = client.tag_bulk(bulk_requests)
for product_id, result in bulk_results.items():
    print(f"\n{product_id} tags: {result['explicitTags']}")
```

### JavaScript/Node.js
```javascript
class VietnameseTaggingClient {
    constructor(baseUrl) {
        this.baseUrl = baseUrl.replace(/\/$/, '');
    }
    
    async healthCheck() {
        const response = await fetch(`${this.baseUrl}/v1/tagging/health`);
        return response.json();
    }
    
    async tagSingle(query, content, timeout = 60000) {
        const controller = new AbortController();
        const timeoutId = setTimeout(() => controller.abort(), timeout);
        
        try {
            const response = await fetch(`${this.baseUrl}/v1/tagging/generate`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    userSearchQuery: query,
                    productContent: content
                }),
                signal: controller.signal
            });
            
            if (!response.ok) {
                throw new Error(`HTTP ${response.status}: ${response.statusText}`);
            }
            
            return await response.json();
        } finally {
            clearTimeout(timeoutId);
        }
    }
    
    async tagBulk(requests, timeout = 120000) {
        const controller = new AbortController();
        const timeoutId = setTimeout(() => controller.abort(), timeout);
        
        try {
            const response = await fetch(`${this.baseUrl}/v1/tagging/bulk`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ requests }),
                signal: controller.signal
            });
            
            if (!response.ok) {
                throw new Error(`HTTP ${response.status}: ${response.statusText}`);
            }
            
            return await response.json();
        } finally {
            clearTimeout(timeoutId);
        }
    }
}

// Usage
const client = new VietnameseTaggingClient('https://your-domain.com/api');

(async () => {
    try {
        // Health check
        const health = await client.healthCheck();
        console.log(`Service status: ${health.status}`);
        
        // Single tagging
        const result = await client.tagSingle(
            'áo thun nam',
            'Áo thun nam cotton phù hợp mùa hè, chất liệu mềm mại'
        );
        
        console.log('Extracted tags:', result.explicitTags);
        
        // Bulk tagging
        const bulkRequests = {
            shirt: {
                userSearchQuery: 'áo thun',
                productContent: 'Áo thun nam cotton chất lượng cao'
            },
            phone: {
                userSearchQuery: 'điện thoại',
                productContent: 'iPhone 15 Pro Max 256GB màu titan'
            }
        };
        
        const bulkResults = await client.tagBulk(bulkRequests);
        
        Object.entries(bulkResults).forEach(([productId, result]) => {
            console.log(`\n${productId} tags:`, result.explicitTags);
        });
        
    } catch (error) {
        console.error('Error:', error.message);
    }
})();
```

### PHP
```php
<?php

class VietnameseTaggingClient {
    private $baseUrl;
    private $httpClient;
    
    public function __construct($baseUrl) {
        $this->baseUrl = rtrim($baseUrl, '/');
        $this->httpClient = new \GuzzleHttp\Client([
            'timeout' => 60,
            'headers' => [
                'Content-Type' => 'application/json',
                'User-Agent' => 'VietnameseTagging-PHP-Client/1.0'
            ]
        ]);
    }
    
    public function healthCheck() {
        $response = $this->httpClient->get($this->baseUrl . '/v1/tagging/health');
        return json_decode($response->getBody(), true);
    }
    
    public function tagSingle($query, $content, $timeout = 60) {
        $response = $this->httpClient->post($this->baseUrl . '/v1/tagging/generate', [
            'json' => [
                'userSearchQuery' => $query,
                'productContent' => $content
            ],
            'timeout' => $timeout
        ]);
        
        return json_decode($response->getBody(), true);
    }
    
    public function tagBulk($requests, $timeout = 120) {
        $response = $this->httpClient->post($this->baseUrl . '/v1/tagging/bulk', [
            'json' => ['requests' => $requests],
            'timeout' => $timeout
        ]);
        
        return json_decode($response->getBody(), true);
    }
}

// Usage
$client = new VietnameseTaggingClient('https://your-domain.com/api');

try {
    // Health check
    $health = $client->healthCheck();
    echo "Service status: " . $health['status'] . "\n";
    
    // Single tagging
    $result = $client->tagSingle(
        'áo thun nam',
        'Áo thun nam cotton phù hợp mùa hè, chất liệu mềm mại'
    );
    
    echo "Extracted tags: " . implode(', ', $result['explicitTags']) . "\n";
    
} catch (Exception $e) {
    echo "Error: " . $e->getMessage() . "\n";
}
?>
```

---

## ⚡ Performance Guidelines

### Request Optimization
- **Single requests**: ~10-15 seconds processing time
- **Bulk requests**: Process multiple products in parallel
- **Caching**: Results are cached for 24 hours by default
- **Rate limiting**: 10 requests per minute per IP

### Best Practices
1. **Use bulk endpoints** for multiple products to reduce latency
2. **Implement retry logic** with exponential backoff
3. **Cache results** on your side for frequently accessed content
4. **Set appropriate timeouts** (60s for single, 120s for bulk)
5. **Monitor service health** before making requests

### Error Handling
```python
import time
import random

def tag_with_retry(client, query, content, max_retries=3):
    for attempt in range(max_retries):
        try:
            return client.tag_single(query, content)
        except requests.exceptions.Timeout:
            if attempt < max_retries - 1:
                # Exponential backoff
                delay = 2 ** attempt + random.uniform(0, 1)
                time.sleep(delay)
                continue
            raise
        except requests.exceptions.HTTPError as e:
            if e.response.status_code == 429:  # Rate limited
                time.sleep(60)  # Wait 1 minute
                continue
            raise
```

---

## 📈 Monitoring

### Metrics Endpoint
```http
GET /actuator/metrics
```

### Custom Metrics
- `tagging.requests.total` - Total requests processed
- `tagging.processing.time` - Processing time distribution
- `tagging.cache.hit.rate` - Cache hit rate
- `tagging.ai.model.calls` - AI model invocation count

---

## 🐛 Troubleshooting

### Common Issues

**Timeout Errors:**
- Increase client timeout to 60+ seconds
- Use bulk endpoints for multiple requests
- Check server load and scaling

**Rate Limiting:**
- Implement backoff and retry logic
- Consider API key authentication for higher limits
- Use bulk endpoints to reduce request count

**Invalid Response:**
- Validate JSON request format
- Check Content-Type header
- Ensure required fields are present

**Service Unavailable:**
- Check health endpoint first
- Verify network connectivity
- Monitor service logs

### Support
- Health endpoint: `GET /v1/tagging/health`
- Service metrics: `GET /actuator/health`
- Contact system administrator for API keys and higher rate limits
