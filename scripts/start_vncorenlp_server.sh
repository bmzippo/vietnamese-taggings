#!/bin/bash
# Start VnCoreNLP server in background
echo "Starting VnCoreNLP server..."

# Kill any existing VnCoreNLP processes
pkill -f "VnCoreNLP"

# Start VnCoreNLP server with wseg annotator only
nohup java -Xmx1g -jar /Users/1-tiennv-m/1MG/AIModel/VnCoreNLP/VnCoreNLP-1.1.1.jar -p 9000 -annotators wseg > /tmp/vncorenlp.log 2>&1 &

# Wait for server to start
echo "Waiting for VnCoreNLP server to start..."
sleep 15

# Check if server is running
if curl -s http://localhost:9000/live > /dev/null; then
    echo "VnCoreNLP server is running on port 9000"
else
    echo "Failed to start VnCoreNLP server"
    exit 1
fi
