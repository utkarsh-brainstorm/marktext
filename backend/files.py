import os
import re
import json
import shutil
import tempfile
from pathlib import Path
from typing import List, Dict, Any, Optional
from datetime import datetime
from fastapi import HTTPException
from pydantic import BaseModel

from .security import (
    WORKSPACE_DIR,
    STORAGE_DIR,
    resolve_safe_workspace_path,
    is_markdown_file,
    ALLOWED_TEXT_EXTENSIONS
)

RECENT_FILES_PATH = STORAGE_DIR / "recent_files.json"

class FileNode(BaseModel):
    name: str
    path: str
    is_dir: bool
    size: int = 0
    modified: float = 0
    children: Optional[List['FileNode']] = None

def get_workspace_tree(dir_path: Optional[Path] = None) -> List[Dict[str, Any]]:
    """Builds a hierarchical tree of files and directories in the workspace."""
    current = dir_path or WORKSPACE_DIR
    items: List[Dict[str, Any]] = []

    try:
        entries = sorted(list(current.iterdir()), key=lambda p: (not p.is_dir(), p.name.lower()))
    except Exception as e:
        return items

    for entry in entries:
        # Ignore hidden files/dirs like .git
        if entry.name.startswith("."):
            continue

        rel_path = entry.relative_to(WORKSPACE_DIR).as_posix()
        stat = entry.stat()
        is_dir = entry.is_dir()

        node: Dict[str, Any] = {
            "name": entry.name,
            "path": rel_path,
            "is_dir": is_dir,
            "size": stat.st_size if not is_dir else 0,
            "modified": stat.st_mtime
        }

        if is_dir:
            node["children"] = get_workspace_tree(entry)

        items.append(node)

    return items

def read_workspace_file(subpath: str) -> Dict[str, Any]:
    """Reads a file from the workspace safely."""
    path = resolve_safe_workspace_path(subpath)
    if path.is_dir():
        raise HTTPException(status_code=400, detail="Cannot read a directory as a file")

    try:
        content = path.read_text(encoding="utf-8")
    except UnicodeDecodeError:
        try:
            content = path.read_text(encoding="latin-1")
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"Failed to read file encoding: {str(e)}")
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"Failed to read file: {str(e)}")

    stat = path.stat()
    rel_path = path.relative_to(WORKSPACE_DIR).as_posix()

    # Track in recent files
    add_recent_file(rel_path)

    return {
        "path": rel_path,
        "name": path.name,
        "content": content,
        "size": stat.st_size,
        "modified": stat.st_mtime
    }

def atomic_write_workspace_file(subpath: str, content: str) -> Dict[str, Any]:
    """Writes content to a file atomically using a temporary file in the same directory."""
    path = resolve_safe_workspace_path(subpath, allow_missing=True)

    # Ensure parent directory exists
    path.parent.mkdir(parents=True, exist_ok=True)

    # Atomic write pattern: write to a temp file in same directory, then replace
    temp_file = None
    try:
        with tempfile.NamedTemporaryFile("w", encoding="utf-8", dir=str(path.parent), delete=False) as tf:
            temp_file = tf.name
            tf.write(content)
            tf.flush()
            os.fsync(tf.fileno())

        os.replace(temp_file, str(path))
    except Exception as e:
        if temp_file and os.path.exists(temp_file):
            try:
                os.remove(temp_file)
            except Exception:
                pass
        raise HTTPException(status_code=500, detail=f"Failed to write file atomically: {str(e)}")

    stat = path.stat()
    rel_path = path.relative_to(WORKSPACE_DIR).as_posix()
    add_recent_file(rel_path)

    return {
        "success": True,
        "path": rel_path,
        "name": path.name,
        "size": stat.st_size,
        "modified": stat.st_mtime
    }

def create_workspace_item(subpath: str, is_dir: bool = False, content: str = "") -> Dict[str, Any]:
    """Creates a new file or directory inside the workspace."""
    path = resolve_safe_workspace_path(subpath, allow_missing=True)

    if path.exists():
        raise HTTPException(status_code=409, detail="File or directory already exists")

    if is_dir:
        path.mkdir(parents=True, exist_ok=True)
    else:
        path.parent.mkdir(parents=True, exist_ok=True)
        atomic_write_workspace_file(subpath, content)

    stat = path.stat()
    rel_path = path.relative_to(WORKSPACE_DIR).as_posix()

    return {
        "success": True,
        "path": rel_path,
        "name": path.name,
        "is_dir": is_dir,
        "modified": stat.st_mtime
    }

def rename_workspace_item(old_subpath: str, new_subpath: str) -> Dict[str, Any]:
    """Renames/moves a file or directory inside the workspace."""
    old_path = resolve_safe_workspace_path(old_subpath)
    new_path = resolve_safe_workspace_path(new_subpath, allow_missing=True)

    if new_path.exists():
        raise HTTPException(status_code=409, detail="Target name already exists")

    new_path.parent.mkdir(parents=True, exist_ok=True)

    try:
        old_path.rename(new_path)
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"Failed to rename: {str(e)}")

    rel_new = new_path.relative_to(WORKSPACE_DIR).as_posix()

    # Update recent files if needed
    update_recent_file_rename(old_subpath, rel_new)

    return {
        "success": True,
        "old_path": old_subpath,
        "new_path": rel_new,
        "name": new_path.name
    }

def delete_workspace_item(subpath: str) -> Dict[str, Any]:
    """Deletes a file or directory inside the workspace."""
    path = resolve_safe_workspace_path(subpath)

    try:
        if path.is_dir():
            shutil.rmtree(str(path))
        else:
            path.unlink()
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"Failed to delete: {str(e)}")

    remove_recent_file(subpath)

    return {
        "success": True,
        "path": subpath
    }

def search_workspace(query: str) -> List[Dict[str, Any]]:
    """Fast regex or substring search across markdown files in the workspace."""
    results: List[Dict[str, Any]] = []
    if not query or len(query.strip()) == 0:
        return results

    q_lower = query.lower()

    for root, dirs, files in os.walk(str(WORKSPACE_DIR)):
        # Ignore hidden directories
        dirs[:] = [d for d in dirs if not d.startswith(".")]

        for fname in files:
            if fname.startswith("."):
                continue

            fpath = Path(root) / fname
            if not is_markdown_file(fpath):
                continue

            try:
                rel_path = fpath.relative_to(WORKSPACE_DIR).as_posix()
                content = fpath.read_text(encoding="utf-8", errors="ignore")
                lines = content.splitlines()

                matches = []
                for idx, line in enumerate(lines):
                    if q_lower in line.lower():
                        matches.append({
                            "line": idx + 1,
                            "text": line.strip()[:160]
                        })

                if matches:
                    results.append({
                        "path": rel_path,
                        "name": fname,
                        "matches": matches
                    })
            except Exception:
                continue

    return results

def get_recent_files(limit: int = 15) -> List[Dict[str, Any]]:
    """Loads the list of recent files."""
    if not RECENT_FILES_PATH.exists():
        return []
    try:
        with open(RECENT_FILES_PATH, "r", encoding="utf-8") as f:
            data = json.load(f)
            # Filter out files that no longer exist
            valid = []
            for item in data:
                p = WORKSPACE_DIR / item["path"]
                if p.exists() and not p.is_dir():
                    valid.append(item)
            return valid[:limit]
    except Exception:
        return []

def add_recent_file(rel_path: str):
    """Adds or moves a file to top of recent files list."""
    try:
        current = get_recent_files(limit=30)
        current = [c for c in current if c.get("path") != rel_path]
        current.insert(0, {
            "path": rel_path,
            "name": Path(rel_path).name,
            "opened_at": datetime.now().isoformat()
        })
        with open(RECENT_FILES_PATH, "w", encoding="utf-8") as f:
            json.dump(current[:30], f, indent=2)
    except Exception:
        pass

def update_recent_file_rename(old_path: str, new_path: str):
    try:
        current = get_recent_files()
        for item in current:
            if item.get("path") == old_path:
                item["path"] = new_path
                item["name"] = Path(new_path).name
        with open(RECENT_FILES_PATH, "w", encoding="utf-8") as f:
            json.dump(current[:20], f, indent=2)
    except Exception:
        pass

def remove_recent_file(rel_path: str):
    try:
        current = get_recent_files()
        current = [c for c in current if c.get("path") != rel_path]
        with open(RECENT_FILES_PATH, "w", encoding="utf-8") as f:
            json.dump(current, f, indent=2)
    except Exception:
        pass
