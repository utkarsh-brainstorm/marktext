import os
from pathlib import Path
from typing import Optional
from fastapi import HTTPException

# Base paths
BASE_DIR = Path(__file__).resolve().parent.parent
WORKSPACE_DIR = (BASE_DIR / "workspace").resolve()
STORAGE_DIR = (BASE_DIR / "storage").resolve()
IMAGES_DIR = (STORAGE_DIR / "images").resolve()
RECOVERY_DIR = (STORAGE_DIR / "recovery").resolve()

# Ensure directories exist
WORKSPACE_DIR.mkdir(parents=True, exist_ok=True)
IMAGES_DIR.mkdir(parents=True, exist_ok=True)
RECOVERY_DIR.mkdir(parents=True, exist_ok=True)

ALLOWED_TEXT_EXTENSIONS = {
    ".md", ".markdown", ".mdown", ".mkdn", ".mkd", ".mdwn",
    ".txt", ".text", ".json", ".yaml", ".yml", ".html"
}

ALLOWED_IMAGE_EXTENSIONS = {
    ".png", ".jpg", ".jpeg", ".gif", ".svg", ".webp", ".bmp", ".ico"
}

def resolve_safe_workspace_path(subpath: str, allow_missing: bool = False) -> Path:
    """
    Safely resolves a subpath inside the workspace directory.
    Strictly forbids path traversal, absolute paths outside workspace, and symlink breakout.
    """
    if not subpath:
        return WORKSPACE_DIR

    # Normalize away any leading slashes/backslashes
    clean_subpath = subpath.lstrip("/\\")

    # Guard against '..' components directly
    parts = Path(clean_subpath).parts
    if ".." in parts:
        raise HTTPException(status_code=403, detail="Path traversal forbidden")

    target = (WORKSPACE_DIR / clean_subpath).resolve()

    # Ensure target is strictly inside WORKSPACE_DIR
    try:
        target.relative_to(WORKSPACE_DIR)
    except ValueError:
        raise HTTPException(status_code=403, detail="Access outside workspace forbidden")

    if not allow_missing and not target.exists():
        raise HTTPException(status_code=404, detail="File or directory not found")

    return target

def is_markdown_file(path: Path) -> bool:
    return path.suffix.lower() in {".md", ".markdown", ".mdown", ".mkdn", ".mkd", ".mdwn", ".txt"}
