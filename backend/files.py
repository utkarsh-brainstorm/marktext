import os
import json
import shutil
import tempfile
from pathlib import Path
from typing import List, Dict, Any, Optional
from datetime import datetime
from fastapi import HTTPException

from .security import (
    WORKSPACE_DIR,
    STORAGE_DIR,
    resolve_safe_workspace_path,
    is_markdown_file,
    is_binary_bytes,
    ensure_supported_text_path,
)
from .recovery import update_recovery_paths

RECENT_FILES_PATH = STORAGE_DIR / "recent_files.json"

WELCOME_SAMPLE = """# Welcome to MarkText

MarkText is a lightweight, real-time WYSIWYG Markdown editor designed for focused writing.

## Supported Features

- **WYSIWYG Editing**: Real-time rendering powered by the Muya engine.
- **Math Formulas**: Inline physics $E = mc^2$ and display equations:

$$\\int_0^\\infty e^{-x^2} \\, dx = \\frac{\\sqrt{\\pi}}{2}$$

- **Syntax Highlighted Code Blocks**:

```python
def greet(name: str) -> str:
    return f"Hello, {name}!"

print(greet("MarkText"))
```

- **Tables & Task Lists**:

| Feature | Desktop / Web | Android |
| :--- | :--- | :--- |
| Live WYSIWYG | Supported | Supported |
| Open With (.md) | File Drop | Native Intent |
| PDF & MD Share | Download / Print | Native Share |

- [x] File type validation on import
- [x] Accessible touch scrollbar
- [x] Crisp code block gutters
"""


def ensure_welcome_document() -> None:
    """Create a starter Welcome.md when workspace has no visible files."""
    try:
        visible = [p for p in WORKSPACE_DIR.iterdir() if not p.name.startswith(".")]
        if not visible:
            welcome = WORKSPACE_DIR / "Welcome.md"
            welcome.write_text(WELCOME_SAMPLE, encoding="utf-8")
    except Exception:
        pass


def get_workspace_tree(dir_path: Optional[Path] = None) -> List[Dict[str, Any]]:
    """Build a sorted hierarchical tree of directories and supported text files."""
    ensure_welcome_document()
    current = dir_path or WORKSPACE_DIR
    items: List[Dict[str, Any]] = []

    try:
        entries = sorted(current.iterdir(), key=lambda p: (not p.is_dir(), p.name.lower()))
    except Exception:
        return items

    for entry in entries:
        if entry.name.startswith("."):
            continue

        is_dir = entry.is_dir()
        if not is_dir and not is_markdown_file(entry):
            continue

        rel_path = entry.relative_to(WORKSPACE_DIR).as_posix()
        stat = entry.stat()

        node: Dict[str, Any] = {
            "name": entry.name,
            "path": rel_path,
            "is_dir": is_dir,
            "size": stat.st_size if not is_dir else 0,
            "modified": stat.st_mtime,
        }

        if is_dir:
            node["children"] = get_workspace_tree(entry)

        items.append(node)

    return items


def get_workspace_stats() -> Dict[str, Any]:
    """Return file/folder counts and total workspace byte size."""
    ensure_welcome_document()
    file_count = 0
    folder_count = 0
    total_bytes = 0

    for root, dirs, files in os.walk(str(WORKSPACE_DIR)):
        dirs[:] = [d for d in dirs if not d.startswith(".")]
        folder_count += len(dirs)
        for fname in files:
            if fname.startswith("."):
                continue
            fpath = Path(root) / fname
            if is_markdown_file(fpath):
                file_count += 1
                try:
                    total_bytes += fpath.stat().st_size
                except Exception:
                    pass

    return {
        "workspace_path": str(WORKSPACE_DIR),
        "file_count": file_count,
        "folder_count": folder_count,
        "total_bytes": total_bytes,
    }


def read_workspace_file(subpath: str) -> Dict[str, Any]:
    """Read a validated text/Markdown file from workspace."""
    path = resolve_safe_workspace_path(subpath)
    if path.is_dir():
        raise HTTPException(status_code=400, detail="Cannot read a directory as a file")

    ensure_supported_text_path(path)

    raw = path.read_bytes()
    if is_binary_bytes(raw):
        raise HTTPException(status_code=400, detail=f'Binary content detected in "{path.name}"')

    try:
        content = raw.decode("utf-8")
    except UnicodeDecodeError:
        try:
            content = raw.decode("latin-1")
        except Exception as e:
            raise HTTPException(status_code=500, detail=f"Failed to decode file: {str(e)}")

    stat = path.stat()
    rel_path = path.relative_to(WORKSPACE_DIR).as_posix()
    add_recent_file(rel_path)

    return {
        "path": rel_path,
        "name": path.name,
        "content": content,
        "size": stat.st_size,
        "modified": stat.st_mtime,
    }


def atomic_write_workspace_file(subpath: str, content: str) -> Dict[str, Any]:
    """Write content atomically to a validated Markdown/text path in workspace."""
    path = resolve_safe_workspace_path(subpath, allow_missing=True)
    if path == WORKSPACE_DIR or path.is_dir():
        raise HTTPException(status_code=400, detail="Target path must be a filename")

    ensure_supported_text_path(path)
    if "\x00" in content:
        raise HTTPException(status_code=400, detail="Invalid binary content")

    path.parent.mkdir(parents=True, exist_ok=True)

    temp_file = None
    try:
        with tempfile.NamedTemporaryFile(
            "w", encoding="utf-8", dir=str(path.parent), delete=False
        ) as tf:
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
        "modified": stat.st_mtime,
    }


def create_workspace_item(subpath: str, is_dir: bool = False, content: str = "") -> Dict[str, Any]:
    """Create a new folder or supported Markdown/text document inside workspace."""
    path = resolve_safe_workspace_path(subpath, allow_missing=True)
    if path == WORKSPACE_DIR:
        raise HTTPException(status_code=400, detail="Invalid item name")

    if path.exists():
        raise HTTPException(status_code=409, detail="File or directory already exists")

    if is_dir:
        path.mkdir(parents=True, exist_ok=True)
    else:
        ensure_supported_text_path(path)
        atomic_write_workspace_file(subpath, content)

    stat = path.stat()
    rel_path = path.relative_to(WORKSPACE_DIR).as_posix()

    return {
        "success": True,
        "path": rel_path,
        "name": path.name,
        "is_dir": is_dir,
        "modified": stat.st_mtime,
    }


def rename_workspace_item(old_subpath: str, new_subpath: str) -> Dict[str, Any]:
    """Rename or move a file/directory in workspace, preserving recent/recovery links."""
    old_path = resolve_safe_workspace_path(old_subpath)
    new_path = resolve_safe_workspace_path(new_subpath, allow_missing=True)

    if old_path == WORKSPACE_DIR or new_path == WORKSPACE_DIR:
        raise HTTPException(status_code=400, detail="Cannot rename workspace root")

    if not old_path.is_dir():
        ensure_supported_text_path(new_path)

    if new_path.exists():
        raise HTTPException(status_code=409, detail="Target name already exists")

    new_path.parent.mkdir(parents=True, exist_ok=True)

    try:
        old_path.rename(new_path)
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"Failed to rename: {str(e)}")

    rel_old = old_path.relative_to(WORKSPACE_DIR).as_posix() if old_path != WORKSPACE_DIR else old_subpath
    rel_new = new_path.relative_to(WORKSPACE_DIR).as_posix()

    update_recent_file_rename(rel_old, rel_new)
    update_recovery_paths(rel_old, rel_new)

    return {
        "success": True,
        "old_path": rel_old,
        "new_path": rel_new,
        "name": new_path.name,
    }


def delete_workspace_item(subpath: str) -> Dict[str, Any]:
    """Delete a file or folder in workspace and clean up recent references."""
    path = resolve_safe_workspace_path(subpath)
    if path == WORKSPACE_DIR:
        raise HTTPException(status_code=400, detail="Cannot delete workspace root")

    rel_target = path.relative_to(WORKSPACE_DIR).as_posix()

    try:
        if path.is_dir():
            shutil.rmtree(str(path))
        else:
            path.unlink()
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"Failed to delete: {str(e)}")

    remove_recent_file(rel_target)

    return {
        "success": True,
        "path": rel_target,
    }


def import_external_file(filename: str, raw_bytes: bytes) -> Dict[str, Any]:
    """Validate and save an uploaded Markdown/text file cleanly into workspace."""
    safe_name = Path(filename or "Imported.md").name.strip()
    target_candidate = resolve_safe_workspace_path(safe_name, allow_missing=True)
    ensure_supported_text_path(target_candidate)

    if is_binary_bytes(raw_bytes):
        raise HTTPException(
            status_code=400,
            detail=f'Cannot import "{safe_name}": Binary content detected.',
        )

    try:
        text = raw_bytes.decode("utf-8")
    except UnicodeDecodeError:
        try:
            text = raw_bytes.decode("latin-1")
        except Exception as e:
            raise HTTPException(status_code=400, detail=f"Unsupported encoding: {e}")

    # Pick unique filename if one already exists
    dest = target_candidate
    if dest.exists():
        stem = target_candidate.stem
        suffix = target_candidate.suffix
        counter = 1
        while (WORKSPACE_DIR / f"{stem}_{counter}{suffix}").exists():
            counter += 1
        dest = WORKSPACE_DIR / f"{stem}_{counter}{suffix}"

    rel = dest.relative_to(WORKSPACE_DIR).as_posix()
    atomic_write_workspace_file(rel, text)
    return read_workspace_file(rel)


def search_workspace(query: str) -> List[Dict[str, Any]]:
    """Search across supported text/Markdown files using unified SearchResult schema."""
    results: List[Dict[str, Any]] = []
    if not query or not query.strip():
        return results

    q_lower = query.lower().strip()

    for root, dirs, files in os.walk(str(WORKSPACE_DIR)):
        dirs[:] = sorted(d for d in dirs if not d.startswith("."))

        for fname in sorted(files, key=str.lower):
            if fname.startswith("."):
                continue

            fpath = Path(root) / fname
            if not is_markdown_file(fpath):
                continue

            try:
                raw = fpath.read_bytes()
                if is_binary_bytes(raw):
                    continue
                content = raw.decode("utf-8", errors="ignore")
                rel_path = fpath.relative_to(WORKSPACE_DIR).as_posix()
                lines = content.splitlines()

                matches = []
                for idx, line in enumerate(lines):
                    if q_lower in line.lower():
                        matches.append({
                            "line": idx + 1,
                            "text": line.strip()[:160],
                        })

                if matches or q_lower in fname.lower():
                    results.append({
                        "path": rel_path,
                        "name": fname,
                        "matches": matches[:20],
                    })
            except Exception:
                continue

    return results


def _load_recent_raw() -> List[Dict[str, Any]]:
    if not RECENT_FILES_PATH.exists():
        return []
    try:
        with open(RECENT_FILES_PATH, "r", encoding="utf-8") as f:
            data = json.load(f)
            return data if isinstance(data, list) else []
    except Exception:
        return []


def _save_recent_raw(items: List[Dict[str, Any]]) -> None:
    try:
        RECENT_FILES_PATH.parent.mkdir(parents=True, exist_ok=True)
        with open(RECENT_FILES_PATH, "w", encoding="utf-8") as f:
            json.dump(items[:30], f, indent=2)
    except Exception:
        pass


def get_recent_files(limit: int = 15) -> List[Dict[str, Any]]:
    """Return existing supported recent files up to limit."""
    valid = []
    for item in _load_recent_raw():
        rel = item.get("path", "")
        if not rel:
            continue
        p = WORKSPACE_DIR / rel
        if p.exists() and not p.is_dir() and is_markdown_file(p):
            valid.append(item)
    return valid[:max(1, min(limit, 30))]


def add_recent_file(rel_path: str) -> None:
    """Move or insert file at top of recent list if supported."""
    p = Path(rel_path)
    if not is_markdown_file(p):
        return
    clean_rel = p.as_posix().lstrip("/")
    current = [c for c in _load_recent_raw() if c.get("path") != clean_rel]
    current.insert(0, {
        "path": clean_rel,
        "name": p.name,
        "opened_at": datetime.now().isoformat(),
    })
    _save_recent_raw(current)


def update_recent_file_rename(old_path: str, new_path: str) -> None:
    """Update exact path and any nested child paths in recents after rename."""
    old_clean = old_path.strip("/")
    new_clean = new_path.strip("/")
    prefix = old_clean + "/"
    current = _load_recent_raw()
    for item in current:
        p = (item.get("path") or "").strip("/")
        if p == old_clean:
            item["path"] = new_clean
            item["name"] = Path(new_clean).name
        elif p.startswith(prefix):
            updated = new_clean + p[len(old_clean):]
            item["path"] = updated
            item["name"] = Path(updated).name
    _save_recent_raw(current)


def remove_recent_file(rel_path: str) -> None:
    """Remove deleted file or folder children from recent list."""
    target = rel_path.strip("/")
    prefix = target + "/"
    current = [
        c for c in _load_recent_raw()
        if (c.get("path") or "").strip("/") != target
        and not (c.get("path") or "").strip("/").startswith(prefix)
    ]
    _save_recent_raw(current)
