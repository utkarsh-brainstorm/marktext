import os
from pathlib import Path
from typing import Dict, Any, Optional
from fastapi import FastAPI, HTTPException, UploadFile, File, Form, Response, Query
from fastapi.middleware.cors import CORSMiddleware
from fastapi.staticfiles import StaticFiles
from fastapi.responses import FileResponse, PlainTextResponse, HTMLResponse
from pydantic import BaseModel

from .security import (
    BASE_DIR,
    WORKSPACE_DIR,
    STORAGE_DIR,
    IMAGES_DIR,
    RECOVERY_DIR,
    resolve_safe_workspace_path
)
from .files import (
    get_workspace_tree,
    read_workspace_file,
    atomic_write_workspace_file,
    create_workspace_item,
    rename_workspace_item,
    delete_workspace_item,
    search_workspace,
    get_recent_files,
    add_recent_file
)
from .images import save_uploaded_image
from .recovery import (
    save_recovery_snapshot,
    list_recovery_snapshots,
    remove_recovery_snapshot,
    clear_all_recovery_snapshots
)
from .export import ExportHtmlRequest, generate_export_html_document

app = FastAPI(
    title="MarkText API",
    description="Backend API for MarkText editor",
    version="1.0.0"
)

# CORS middleware for development flexibility
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# ----------------- Request Models -----------------

class WriteFileRequest(BaseModel):
    path: str
    content: str

class CreateItemRequest(BaseModel):
    path: str
    is_dir: bool = False
    content: str = ""

class RenameItemRequest(BaseModel):
    old_path: str
    new_path: str

class RecentFileRequest(BaseModel):
    path: str

class RecoverySnapshotRequest(BaseModel):
    id: str
    pathname: str
    markdown: str
    title: Optional[str] = ""

# ----------------- API Endpoints -----------------

@app.get("/api/health")
def health_check():
    return {"status": "ok", "app": "MarkText Web", "version": "0.1.0"}

@app.get("/api/workspace")
def get_workspace_info():
    return {
        "workspace_path": str(WORKSPACE_DIR),
        "tree": get_workspace_tree()
    }

@app.get("/api/files")
def list_files(dir: Optional[str] = None):
    target = resolve_safe_workspace_path(dir) if dir else WORKSPACE_DIR
    if not target.is_dir():
        raise HTTPException(status_code=400, detail="Target path is not a directory")
    return get_workspace_tree(target)

@app.get("/api/files/read")
def read_file(path: str = Query(..., description="Workspace relative file path")):
    return read_workspace_file(path)

@app.post("/api/files/write")
def write_file(req: WriteFileRequest):
    return atomic_write_workspace_file(req.path, req.content)

@app.post("/api/files/create")
def create_item(req: CreateItemRequest):
    return create_workspace_item(req.path, is_dir=req.is_dir, content=req.content)

@app.post("/api/files/rename")
def rename_item(req: RenameItemRequest):
    return rename_workspace_item(req.old_path, req.new_path)

@app.delete("/api/files/delete")
def delete_item(path: str = Query(..., description="Workspace relative path")):
    return delete_workspace_item(path)

@app.get("/api/files/search")
def search_in_workspace(q: str = Query(..., min_length=1)):
    return search_workspace(q)

@app.get("/api/files/recent")
def list_recent_files(limit: int = 15):
    return get_recent_files(limit=limit)

@app.post("/api/files/recent")
def add_to_recent(req: RecentFileRequest):
    add_recent_file(req.path)
    return {"success": True}

@app.get("/api/files/raw/{subpath:path}")
def serve_raw_workspace_file(subpath: str):
    path = resolve_safe_workspace_path(subpath)
    if not path.is_file():
        raise HTTPException(status_code=404, detail="File not found")
    return FileResponse(str(path))

# ----------------- Image Uploads -----------------

@app.post("/api/files/upload")
async def upload_image(
    file: UploadFile = File(...),
    doc_dir: Optional[str] = Form(None)
):
    return save_uploaded_image(file, relative_doc_dir=doc_dir)

# ----------------- Recovery API -----------------

@app.get("/api/recovery")
def get_recovery_snapshots():
    return list_recovery_snapshots()

@app.post("/api/recovery")
def save_recovery(req: RecoverySnapshotRequest):
    return save_recovery_snapshot(req.id, req.pathname, req.markdown, req.title or "")

@app.delete("/api/recovery/{doc_id}")
def delete_recovery(doc_id: str):
    return remove_recovery_snapshot(doc_id)

@app.delete("/api/recovery")
def clear_all_recovery():
    return clear_all_recovery_snapshots()

# ----------------- Export API -----------------

@app.post("/api/export/html")
def export_html(req: ExportHtmlRequest):
    full_html = generate_export_html_document(req)
    filename = f"{Path(req.title or 'document').stem}.html"
    return Response(
        content=full_html,
        media_type="text/html",
        headers={"Content-Disposition": f'attachment; filename="{filename}"'}
    )

@app.post("/api/export/pdf")
def export_pdf(req: ExportHtmlRequest):
    """
    Returns print-optimized HTML ready for browser window.print() or headless export.
    """
    full_html = generate_export_html_document(req)
    return HTMLResponse(content=full_html)

# ----------------- Static Mounts -----------------

# Mount image storage
app.mount("/api/storage/images", StaticFiles(directory=str(IMAGES_DIR)), name="storage_images")

# Serve frontend build if dist directory exists
FRONTEND_DIST = (BASE_DIR / "frontend" / "dist").resolve()
if FRONTEND_DIST.exists():
    app.mount("/assets", StaticFiles(directory=str(FRONTEND_DIST / "assets")), name="frontend_assets")

    @app.get("/{full_path:path}")
    def serve_frontend(full_path: str):
        file_path = FRONTEND_DIST / full_path
        if full_path and file_path.is_file():
            return FileResponse(str(file_path))
        index_file = FRONTEND_DIST / "index.html"
        if index_file.exists():
            return FileResponse(str(index_file))
        return PlainTextResponse("MarkText Web frontend is building. Please refresh in a moment.")
