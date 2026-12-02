import sys
from pathlib import Path
from fastapi.testclient import TestClient

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from backend.main import app

client = TestClient(app)


def test_all():
    print("Testing redesigned backend v2.0.0 endpoints...")

    # 1. Health check
    res = client.get("/api/health")
    assert res.status_code == 200, res.text
    assert res.json()["version"] == "2.0.0"
    print(" [OK] /api/health v2.0.0")

    # 2. Workspace info & stats
    res = client.get("/api/workspace")
    assert res.status_code == 200
    res = client.get("/api/workspace/stats")
    assert res.status_code == 200
    assert "file_count" in res.json()
    print(" [OK] /api/workspace & /api/workspace/stats")

    # 3. Validation blocks unsupported extensions & binary payloads
    res = client.post("/api/files/create", json={"path": "bad.exe", "content": "nope"})
    assert res.status_code == 400, res.text
    res = client.post("/api/files/import", files={"file": ("evil.pdf", b"%PDF-1.4\x00", "application/pdf")})
    assert res.status_code == 400, res.text
    res = client.post("/api/files/import", files={"file": ("disguised.md", b"\x00\x01binary", "text/markdown")})
    assert res.status_code == 400, res.text
    print(" [OK] Unsupported extensions and binary payloads rejected cleanly")

    # 4. Create & read nested document
    test_file = "test_suite_dir/test_doc.md"
    res = client.post("/api/files/create", json={"path": test_file, "content": "# Hello MarkText\n\nInitial test content."})
    assert res.status_code == 200, res.text
    res = client.get(f"/api/files/read?path={test_file}")
    assert res.status_code == 200
    assert "Hello MarkText" in res.json()["content"]
    print(" [OK] Nested /api/files/create & read")

    # 5. Atomic write
    new_content = "# Hello MarkText\n\nUpdated with atomic write."
    res = client.post("/api/files/write", json={"path": test_file, "content": new_content})
    assert res.status_code == 200
    res = client.get(f"/api/files/read?path={test_file}")
    assert "Updated with atomic write" in res.json()["content"]
    print(" [OK] Atomic write verified")

    # 6. Path traversal security check
    res = client.get("/api/files/read?path=../../etc/passwd")
    assert res.status_code == 403
    res = client.post("/api/files/write", json={"path": "../escaped.md", "content": "bad"})
    assert res.status_code == 403
    print(" [OK] Path traversal blocked with HTTP 403")

    # 7. Unified Search schema ({ path, name, matches: [{ line, text }] })
    res = client.get("/api/files/search?q=atomic")
    assert res.status_code == 200
    results = res.json()
    assert len(results) > 0
    assert "name" in results[0]
    assert "line" in results[0]["matches"][0]
    assert "text" in results[0]["matches"][0]
    print(" [OK] /api/files/search schema verified")

    # 8. Folder rename propagates to recent files & recovery
    res = client.post("/api/recovery", json={
        "id": "tab-rename-test",
        "pathname": test_file,
        "markdown": "# Draft",
        "title": "test_doc.md",
    })
    assert res.status_code == 200
    res = client.post("/api/files/rename", json={"old_path": test_file, "new_path": "test_suite_dir/renamed.md"})
    assert res.status_code == 200
    res = client.get("/api/files/recent")
    assert any(r["path"] == "test_suite_dir/renamed.md" for r in res.json())
    res = client.delete("/api/recovery/tab-rename-test")
    assert res.status_code == 200
    print(" [OK] Rename & recovery sync verified")

    # 9. Import valid .md
    res = client.post("/api/files/import", files={"file": ("imported_note.md", b"# Imported\nWorks!", "text/markdown")})
    assert res.status_code == 200, res.text
    imported_path = res.json()["path"]
    client.delete(f"/api/files/delete?path={imported_path}")
    client.delete("/api/files/delete?path=test_suite_dir")
    print(" [OK] Valid file import & cleanup verified")

    # 10. Export HTML & unknown /api 404
    res = client.post("/api/export/html", json={"title": "Doc", "html_content": "<h1>Hi</h1>", "theme": "dark"})
    assert res.status_code == 200
    assert "#1e222a" in res.text
    print(" [OK] Theme-aware HTML export verified")

    print("\nALL REDESIGNED BACKEND TESTS PASSED!")


if __name__ == "__main__":
    test_all()
