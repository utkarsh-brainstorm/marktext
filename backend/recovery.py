import json
import time
from pathlib import Path
from typing import Dict, Any, List
from .security import RECOVERY_DIR

def save_recovery_snapshot(doc_id: str, pathname: str, markdown: str, title: str = "") -> Dict[str, Any]:
    """Saves a recovery snapshot for an unsaved / modified document."""
    snapshot = {
        "id": doc_id,
        "pathname": pathname,
        "markdown": markdown,
        "title": title or Path(pathname or "Untitled").name,
        "timestamp": time.time()
    }

    # Safe filename for document ID
    safe_id = "".join(c for c in doc_id if c.isalnum() or c in ("-", "_"))
    if not safe_id:
        safe_id = "default"

    target = RECOVERY_DIR / f"{safe_id}.json"
    with open(target, "w", encoding="utf-8") as f:
        json.dump(snapshot, f, indent=2)

    return {"success": True, "id": doc_id}

def list_recovery_snapshots() -> List[Dict[str, Any]]:
    """Lists all pending recovery snapshots from unexpected shutdowns."""
    snapshots: List[Dict[str, Any]] = []
    if not RECOVERY_DIR.exists():
        return snapshots

    for f in RECOVERY_DIR.glob("*.json"):
        try:
            with open(f, "r", encoding="utf-8") as fp:
                data = json.load(fp)
                snapshots.append(data)
        except Exception:
            continue

    # Sort newest first
    snapshots.sort(key=lambda x: x.get("timestamp", 0), reverse=True)
    return snapshots

def remove_recovery_snapshot(doc_id: str) -> Dict[str, Any]:
    """Removes recovery snapshot when document is cleanly saved or tab closed."""
    safe_id = "".join(c for c in doc_id if c.isalnum() or c in ("-", "_"))
    target = RECOVERY_DIR / f"{safe_id}.json"
    if target.exists():
        try:
            target.unlink()
        except Exception:
            pass
    return {"success": True}

def clear_all_recovery_snapshots() -> Dict[str, Any]:
    """Clears all recovery snapshots."""
    for f in RECOVERY_DIR.glob("*.json"):
        try:
            f.unlink()
        except Exception:
            pass
    return {"success": True}
