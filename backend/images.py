import os
import hashlib
import uuid
from pathlib import Path
from typing import Dict, Any, Optional
from fastapi import HTTPException, UploadFile
from .security import (
    IMAGES_DIR,
    WORKSPACE_DIR,
    ALLOWED_IMAGE_EXTENSIONS,
    resolve_safe_workspace_path
)

def save_uploaded_image(
    file: UploadFile,
    relative_doc_dir: Optional[str] = None
) -> Dict[str, Any]:
    """
    Saves an uploaded image or clipboard paste.
    If relative_doc_dir is provided, can save inside the workspace relative to the document.
    Otherwise saves in storage/images/.
    """
    ext = Path(file.filename or "image.png").suffix.lower()
    if ext not in ALLOWED_IMAGE_EXTENSIONS:
        ext = ".png"

    contents = file.file.read()
    if len(contents) == 0:
        raise HTTPException(status_code=400, detail="Empty image uploaded")

    # Generate a content-based SHA256 filename prefix to deduplicate
    sha = hashlib.sha256(contents).hexdigest()[:16]
    target_filename = f"img_{sha}{ext}"

    if relative_doc_dir:
        # Save into workspace doc's assets or images folder
        target_dir = resolve_safe_workspace_path(relative_doc_dir, allow_missing=True)
        target_dir.mkdir(parents=True, exist_ok=True)
        dest_path = target_dir / target_filename
        dest_path.write_bytes(contents)

        rel_to_workspace = dest_path.relative_to(WORKSPACE_DIR).as_posix()
        # Relative link from document dir
        return {
            "success": True,
            "filename": target_filename,
            "url": f"/api/files/raw/{rel_to_workspace}",
            "relative_path": target_filename,
            "workspace_path": rel_to_workspace,
            "size": len(contents)
        }
    else:
        # Save into centralized storage/images/
        dest_path = IMAGES_DIR / target_filename
        dest_path.write_bytes(contents)

        return {
            "success": True,
            "filename": target_filename,
            "url": f"/api/storage/images/{target_filename}",
            "relative_path": f"/api/storage/images/{target_filename}",
            "size": len(contents)
        }
