import html
from typing import Optional
from pydantic import BaseModel


class ExportHtmlRequest(BaseModel):
    title: str = "Document"
    html_content: str
    theme: Optional[str] = "light"
    extra_css: Optional[str] = ""


THEME_STYLES = {
    "light": {
        "bg": "#ffffff",
        "fg": "#24292f",
        "muted": "#57606a",
        "border": "#d0d7de",
        "code_bg": "#f6f8fa",
        "accent": "#0969da",
        "font": '-apple-system, BlinkMacSystemFont, "Segoe UI", Helvetica, Arial, sans-serif',
    },
    "academic": {
        "bg": "#ffffff",
        "fg": "#1f2328",
        "muted": "#4d5562",
        "border": "#d8dee4",
        "code_bg": "#f4f5f7",
        "accent": "#1a4d8f",
        "font": '"Georgia", "Times New Roman", Times, serif',
    },
    "liber": {
        "bg": "#fdfcf9",
        "fg": "#2c2a29",
        "muted": "#6e6862",
        "border": "#e3ded7",
        "code_bg": "#f4f1ec",
        "accent": "#2d6a4f",
        "font": '"Inter", -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif',
    },
    "dark": {
        "bg": "#1e222a",
        "fg": "#d4dae3",
        "muted": "#8b949e",
        "border": "#353c48",
        "code_bg": "#282c34",
        "accent": "#61afef",
        "font": '-apple-system, BlinkMacSystemFont, "Segoe UI", Helvetica, Arial, sans-serif',
    },
}


def generate_export_html_document(req: ExportHtmlRequest) -> str:
    """Wrap exported HTML in a clean, print-optimized standalone HTML5 document."""
    title_escaped = html.escape(req.title or "MarkText Export")

    if "<html" in req.html_content.lower():
        return req.html_content

    t = THEME_STYLES.get((req.theme or "light").lower(), THEME_STYLES["light"])

    return f"""<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>{title_escaped}</title>
  <style>
    :root {{
      --export-bg: {t["bg"]};
      --export-fg: {t["fg"]};
      --export-muted: {t["muted"]};
      --export-border: {t["border"]};
      --export-code-bg: {t["code_bg"]};
      --export-accent: {t["accent"]};
    }}
    * {{
      box-sizing: border-box;
    }}
    body {{
      font-family: {t["font"]};
      line-height: 1.65;
      color: var(--export-fg);
      background: var(--export-bg);
      margin: 0 auto;
      padding: 2rem 1.5rem;
      max-width: 860px;
      word-wrap: break-word;
    }}
    h1, h2, h3, h4, h5, h6 {{
      margin-top: 1.4em;
      margin-bottom: 0.55em;
      line-height: 1.3;
      color: var(--export-fg);
    }}
    h1, h2 {{
      padding-bottom: 0.25em;
      border-bottom: 1px solid var(--export-border);
    }}
    a {{
      color: var(--export-accent);
      text-decoration: none;
    }}
    a:hover {{
      text-decoration: underline;
    }}
    pre, code {{
      font-family: "DejaVu Sans Mono", "Fira Code", Consolas, Monaco, monospace;
      font-size: 0.9em;
    }}
    code {{
      background: var(--export-code-bg);
      padding: 0.18em 0.42em;
      border-radius: 4px;
    }}
    pre {{
      background: var(--export-code-bg);
      border: 1px solid var(--export-border);
      padding: 1rem;
      border-radius: 8px;
      overflow-x: auto;
      line-height: 1.5;
    }}
    pre code {{
      background: transparent;
      padding: 0;
    }}
    table {{
      border-collapse: collapse;
      width: 100%;
      margin: 1rem 0;
    }}
    th, td {{
      border: 1px solid var(--export-border);
      padding: 8px 12px;
      text-align: left;
    }}
    th {{
      background: var(--export-code-bg);
      font-weight: 600;
    }}
    blockquote {{
      border-left: 4px solid var(--export-accent);
      padding: 0.4rem 1rem;
      color: var(--export-muted);
      background: var(--export-code-bg);
      border-radius: 0 6px 6px 0;
      margin: 1rem 0;
    }}
    img {{
      max-width: 100%;
      height: auto;
      border-radius: 6px;
    }}
    hr {{
      border: none;
      border-top: 1px solid var(--export-border);
      margin: 1.5rem 0;
    }}
    @media print {{
      body {{
        padding: 0;
        max-width: 100%;
      }}
      @page {{
        margin: 16mm 14mm;
      }}
      pre, blockquote, table, figure {{
        break-inside: avoid;
      }}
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
