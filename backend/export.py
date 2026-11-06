import html
from typing import Dict, Any, Optional
from pydantic import BaseModel

class ExportHtmlRequest(BaseModel):
    title: str = "Document"
    html_content: str
    theme: Optional[str] = "light"
    extra_css: Optional[str] = ""

def generate_export_html_document(req: ExportHtmlRequest) -> str:
    """Wraps exported HTML with full standalone HTML5 document headers, typography, and styling."""
    title_escaped = html.escape(req.title or "MarkText Export")
    
    # Check if the content is already a full HTML document
    if "<html" in req.html_content.lower():
        return req.html_content

    doc = f"""<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>{title_escaped}</title>
  <style>
    :root {{
      --primary-color: #409eff;
      --font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Helvetica, Arial, sans-serif;
    }}
    body {{
      font-family: var(--font-family);
      line-height: 1.6;
      color: #333;
      background: #fff;
      margin: 0;
      padding: 2rem;
      max-width: 900px;
      margin: 0 auto;
    }}
    @media print {{
      body {{
        padding: 0;
        max-width: 100%;
      }}
      @page {{
        margin: 20mm 15mm 20mm 15mm;
      }}
    }}
    pre, code {{
      font-family: "DejaVu Sans Mono", "Fira Code", Consolas, Monaco, monospace;
      font-size: 0.9em;
    }}
    pre {{
      background: #f6f8fa;
      padding: 1rem;
      border-radius: 6px;
      overflow-x: auto;
    }}
    table {{
      border-collapse: collapse;
      width: 100%;
      margin: 1rem 0;
    }}
    th, td {{
      border: 1px solid #d0d7de;
      padding: 8px 12px;
    }}
    th {{
      background: #f6f8fa;
    }}
    blockquote {{
      border-left: 4px solid #d0d7de;
      padding-left: 1rem;
      color: #57606a;
      margin: 1rem 0;
    }}
    img {{
      max-width: 100%;
      height: auto;
    }}
    {req.extra_css or ""}
  </style>
</head>
<body class="marktext-export-body">
  <article class="markdown-body">
    {req.html_content}
  </article>
</body>
</html>"""
    return doc
