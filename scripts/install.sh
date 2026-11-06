#!/usr/bin/env bash
set -e

# MarkText Web Installation Script
# Fully compatible with Ubuntu PRoot on Android (Termux) and standard Linux

echo "==========================================="
echo "   MarkText Web - Installation"
echo "==========================================="

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

# 1. Setup Python Virtual Environment
echo ">> Setting up Python virtual environment..."
if [ ! -d ".venv" ]; then
    python3 -m venv .venv
fi

echo ">> Installing backend Python dependencies..."
.venv/bin/pip install --upgrade pip
.venv/bin/pip install fastapi uvicorn python-multipart pydantic httpx

# 2. Setup Frontend Dependencies
echo ">> Installing frontend Node.js dependencies..."
cd "$ROOT_DIR/frontend"
if [ ! -d "node_modules" ]; then
    npm install --no-audit --no-fund
fi

echo ">> Building frontend production bundle..."
npm run build

echo "==========================================="
echo "   Installation completed successfully!    "
echo "   Start MarkText Web with:                "
echo "   ./scripts/start.sh                      "
echo "==========================================="
