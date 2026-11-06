# Code Blocks & Diagrams

MarkText Web provides full syntax highlighting and interactive diagram previews.

---

## 1. Mermaid Diagram

```mermaid
flowchart TD
    A[Start: Markdown Input] --> B{WYSIWYG or Source?}
    B -->|WYSIWYG| C[Muya Editor Core]
    B -->|Source Mode| D[CodeMirror 5 Engine]
    C --> E[FastAPI Local Server]
    D --> E
    E --> F[Atomic File Storage]
```

---

## 2. Vega-Lite Chart

```vega-lite
{
  "$schema": "https://vega.github.io/schema/vega-lite/v5.json",
  "description": "MarkText Web Resource Comparison",
  "data": {
    "values": [
      {"engine": "Desktop Electron", "memory": 450},
      {"engine": "MarkText Web", "memory": 48}
    ]
  },
  "mark": "bar",
  "encoding": {
    "x": {"field": "engine", "type": "nominal", "axis": {"labelAngle": 0}, "title": "Application Architecture"},
    "y": {"field": "memory", "type": "quantitative", "title": "Memory Usage (MB)"},
    "color": {"field": "engine", "type": "nominal", "legend": null}
  }
}
```

---

## 3. Sequence Diagram

```sequence
User->MarkText Web: Type Markdown
MarkText Web->Muya Core: json-change event
Muya Core->DOM: WYSIWYG Rendering
MarkText Web->FastAPI: Autosave Snapshot
FastAPI-->MarkText Web: HTTP 200 (Saved)
```

---

## 4. Flowchart (flowchart.js)

```flowchart
st=>start: Start
op=>operation: Edit Markdown
cond=>condition: Save?
sub=>subroutine: Atomic File Write
e=>end: Document Saved

st->op->cond
cond(yes)->sub->e
cond(no)->op
```

---

## 5. PlantUML Diagram

```plantuml
@startuml
skinparam handwritten false
actor User
participant "MarkText Web" as UI
participant "FastAPI" as Backend
database "Workspace" as Disk

User -> UI: Save File (Ctrl+S)
UI -> Backend: POST /api/files/write
Backend -> Disk: Atomic Replace
Disk --> Backend: Written
Backend --> UI: {success: true}
@enduml
```

---

## 6. Code Syntax Highlighting (PrismJS)

### Python

```python
import os
from pathlib import Path
from fastapi import FastAPI

app = FastAPI(title="MarkText Web")

@app.get("/api/health")
def health():
    return {"status": "ok", "editor": "MarkText Web", "ram": "<50MB"}
```

### TypeScript

```typescript
import { Muya } from '@muyajs/core'

const muya = new Muya(document.getElementById('editor')!, {
  markdown: '# Hello MarkText Web',
  math: true
})
muya.init({ focus: true })
```
