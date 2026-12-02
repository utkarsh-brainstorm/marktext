import json
import time
from datetime import datetime, timezone
from pathlib import Path
from typing import Dict, Any, List
from .security import RECOVERY_DIR


def _safe_snapshot_path(doc_id: str) -> Path:
    safe_id = "".join(c for c in doc_id if c.isalnum() or c in ("-", "_"))
    if not safe_id:
        safe_id = "default"
    return RECOVERY_DIR / f"{safe_id}.json"


def save_recovery_snapshot(doc_id: str, pathname: str, markdown: str, title: str = "") -> Dict[str, Any]:
    """Save an unsaved document snapshot atomically for crash recovery."""
    now = time.time()
    snapshot = {
        "id": doc_id,
        "pathname": pathname,
        "markdown": markdown,
        "title": title or Path(pathname or "Untitled.md").name,
        "timestamp": now,
        "saved_at": datetime.fromtimestamp(now, tz=timezone.utc).isoformat(),
    }

    target = _safe_snapshot_path(doc_id)
    with open(target, "w", encoding="utf-8") as f:
        json.dump(snapshot, f, indent=2)

    return {"success": True, "id": doc_id}


def list_recovery_snapshots() -> List[Dict[str, Any]]:
    """List pending crash recovery snapshots ordered newest first."""
    snapshots: List[Dict[str, Any]] = []
    if not RECOVERY_DIR.exists():
        return snapshots

    for f in RECOVERY_DIR.glob("*.json"):
        try:
            with open(f, "r", encoding="utf-8") as fp:
                data = json.load(fp)
                if "saved_at" not in data and "timestamp" in data:
                    data["saved_at"] = datetime.fromtimestamp(
                        data["timestamp"], tz=timezone.utc
                    ).isoformat()
                snapshots.append(data)
        except Exception:
            continue

    snapshots.sort(key=lambda x: x.get("timestamp", 0), reverse=True)
    return snapshots


def remove_recovery_snapshot(doc_id: str) -> Dict[str, Any]:
    """Remove recovery snapshot when document is saved or tab closed."""
    target = _safe_snapshot_path(doc_id)
    if target.exists():
        try:
            target.unlink()
        except Exception:
            pass
    return {"success": True}


def update_recovery_paths(old_subpath: str, new_subpath: str) -> None:
    """Update recovery snapshot pathnames if a workspace file or folder is renamed."""
    old_norm = old_subpath.strip("/")
    new_norm = new_subpath.strip("/")
    prefix = old_norm + "/"
    for f in RECOVERY_DIR.glob("*.json"):
        try:
            with open(f, "r", encoding="utf-8") as fp:
                data = json.load(fp)
            pathname = (data.get("pathname") or "").strip("/")
            changed = False
            if pathname == old_norm:
                data["pathname"] = new_norm
                data["title"] = Path(new_norm).name
                changed = True
            elif pathname.startswith(prefix):
                updated = new_norm + pathname[len(old_norm):]
                data["pathname"] = updated
                data["title"] = Path(updated).name
                changed = True
            if changed:
                with open(f, "w", encoding="utf-8") as fp:
                    json.dump(data, fp, indent=2)
        except Exception:
            continue


def clear_all_recovery_snapshots() -> Dict[str, Any]:
    """Remove all stored recovery snapshots."""
    for f in RECOVERY_DIR.glob("*.json"):
        try:
            f.unlink()
        except Exception:
            pass
    return {"success": True}
