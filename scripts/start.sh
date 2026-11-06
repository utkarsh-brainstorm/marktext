#!/usr/bin/env bash
set -e

# MarkText Web Startup Script
# Runs the local client-server Markdown editor on port 8765

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

HOST="${HOST:-127.0.0.1}"
PORT="${PORT:-8765}"

# Check for Python venv
if [ ! -d "$ROOT_DIR/.venv" ]; then
    echo "Error: Python virtual environment not found. Please run ./scripts/install.sh first."
    exit 1
fi

# Ensure workspace and storage directories exist
mkdir -p "$ROOT_DIR/workspace"
mkdir -p "$ROOT_DIR/storage/images"
mkdir -p "$ROOT_DIR/storage/recovery"

# Check if frontend is built
if [ ! -d "$ROOT_DIR/frontend/dist" ]; then
    echo ">> Frontend dist not found. Building frontend..."
    cd "$ROOT_DIR/frontend"
    npm run build
    cd "$ROOT_DIR"
fi

echo "=========================================================="
echo "   MarkText Web is running!"
echo "   Accessible at: http://${HOST}:${PORT}"
echo "   Workspace dir: $ROOT_DIR/workspace"
echo "   Press Ctrl+C to stop the server."
echo "=========================================================="

exec "$ROOT_DIR/.venv/bin/uvicorn" backend.main:app --host "$HOST" --port "$PORT" --workers 1
