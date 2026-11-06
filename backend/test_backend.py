import os
import sys
from pathlib import Path
from fastapi.testclient import TestClient

# Add project root to sys.path
sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from backend.main import app
from backend.security import WORKSPACE_DIR

client = TestClient(app)

def test_all():
    print("Testing backend endpoints...")

    # 1. Health check
    res = client.get("/api/health")
    assert res.status_code == 200, res.text
    print(" [OK] /api/health:", res.json())

    # 2. Workspace info
    res = client.get("/api/workspace")
    assert res.status_code == 200
    print(" [OK] /api/workspace tree loaded")

    # 3. Create document
    test_file = "test_doc.md"
    res = client.post("/api/files/create", json={"path": test_file, "content": "# Hello MarkText Web\n\nInitial test content."})
    assert res.status_code == 200, res.text
    print(" [OK] /api/files/create successful")

    # 4. Read document
    res = client.get(f"/api/files/read?path={test_file}")
    assert res.status_code == 200
    data = res.json()
    assert "Hello MarkText Web" in data["content"]
    print(" [OK] /api/files/read content verified")

    # 5. Atomic write
    new_content = "# Hello MarkText Web\n\nUpdated with atomic write."
    res = client.post("/api/files/write", json={"path": test_file, "content": new_content})
    assert res.status_code == 200
    res = client.get(f"/api/files/read?path={test_file}")
    assert "Updated with atomic write" in res.json()["content"]
    print(" [OK] /api/files/write atomic verification successful")

    # 6. Path traversal security check
    res = client.get("/api/files/read?path=../../etc/passwd")
    assert res.status_code == 403, f"Expected 403, got {res.status_code}"
    res = client.post("/api/files/write", json={"path": "../escaped.txt", "content": "bad"})
    assert res.status_code == 403
    print(" [OK] Path traversal attacks blocked with HTTP 403")

    # 7. Search in workspace
    res = client.get("/api/files/search?q=atomic")
    assert res.status_code == 200
    results = res.json()
    assert len(results) > 0
    print(f" [OK] /api/files/search found {len(results)} matches")

    # 8. Recovery snapshot
    res = client.post("/api/recovery", json={
        "id": "tab-123",
        "pathname": test_file,
        "markdown": "# Unsaved draft",
        "title": "test_doc.md"
    })
    assert res.status_code == 200
    res = client.get("/api/recovery")
    assert res.status_code == 200
    snapshots = res.json()
    assert any(s["id"] == "tab-123" for s in snapshots)
    res = client.delete("/api/recovery/tab-123")
    assert res.status_code == 200
    print(" [OK] /api/recovery save, list, delete verified")

    # 9. Rename document
    renamed_file = "renamed_doc.md"
    res = client.post("/api/files/rename", json={"old_path": test_file, "new_path": renamed_file})
    assert res.status_code == 200
    res = client.get(f"/api/files/read?path={renamed_file}")
    assert res.status_code == 200
    print(" [OK] /api/files/rename verified")

    # 10. Delete document
    res = client.delete(f"/api/files/delete?path={renamed_file}")
    assert res.status_code == 200
    res = client.get(f"/api/files/read?path={renamed_file}")
    assert res.status_code == 404
    print(" [OK] /api/files/delete verified")

    print("\nALL BACKEND TESTS PASSED SUCCESSFULLY!")

if __name__ == "__main__":
    test_all()
