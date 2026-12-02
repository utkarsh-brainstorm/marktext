from pathlib import Path
from fastapi import HTTPException

BASE_DIR = Path(__file__).resolve().parent.parent
WORKSPACE_DIR = (BASE_DIR / "workspace").resolve()
STORAGE_DIR = (BASE_DIR / "storage").resolve()
IMAGES_DIR = (STORAGE_DIR / "images").resolve()
RECOVERY_DIR = (STORAGE_DIR / "recovery").resolve()

WORKSPACE_DIR.mkdir(parents=True, exist_ok=True)
IMAGES_DIR.mkdir(parents=True, exist_ok=True)
RECOVERY_DIR.mkdir(parents=True, exist_ok=True)

ALLOWED_TEXT_EXTENSIONS = {
    ".md",
    ".markdown",
    ".mdown",
    ".mkdn",
    ".mmd",
    ".mkd",
    ".mdwn",
    ".mdtxt",
    ".mdtext",
    ".txt",
    ".text",
}

ALLOWED_IMAGE_EXTENSIONS = {
    ".png",
    ".jpg",
    ".jpeg",
    ".gif",
    ".svg",
    ".webp",
    ".bmp",
    ".ico",
}


def resolve_safe_workspace_path(subpath: str, allow_missing: bool = False) -> Path:
    """Safely resolve a subpath inside WORKSPACE_DIR, blocking traversal and escapes."""
    if not subpath or not subpath.strip():
        return WORKSPACE_DIR

    normalized = subpath.replace("\\", "/").lstrip("/")
    if "\x00" in normalized:
        raise HTTPException(status_code=400, detail="Invalid null byte in path")

    parts = Path(normalized).parts
    if ".." in parts:
        raise HTTPException(status_code=403, detail="Path traversal forbidden")

    target = (WORKSPACE_DIR / normalized).resolve()

    try:
        target.relative_to(WORKSPACE_DIR)
    except ValueError:
        raise HTTPException(status_code=403, detail="Access outside workspace forbidden")

    if not allow_missing and not target.exists():
        raise HTTPException(status_code=404, detail="File or directory not found")

    return target


def is_markdown_file(path: Path) -> bool:
    """Return True if path has a supported Markdown or plain text extension."""
    return path.suffix.lower() in ALLOWED_TEXT_EXTENSIONS


def is_binary_bytes(raw: bytes) -> bool:
    """Detect NUL bytes or non-text control payloads indicating binary content."""
    if not raw:
        return False
    sample = raw[:8192]
    if b"\x00" in sample:
        return True
    # High proportion of non-printable control characters excluding tab/lf/cr/ff
    control = sum(1 for b in sample if b < 32 and b not in (9, 10, 12, 13))
    return (control / len(sample)) > 0.1


def ensure_supported_text_path(path: Path) -> None:
    """Validate that a file target uses a supported Markdown or text extension."""
    if not is_markdown_file(path):
        ext = path.suffix or "(no extension)"
        raise HTTPException(
            status_code=400,
            detail=(
                f'Unsupported file type "{ext}" for "{path.name}". '
                "MarkText supports Markdown (.md, .markdown) and plain text (.txt) files."
            ),
        )
