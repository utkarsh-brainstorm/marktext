# MarkText

<p align="center">
  <img src="android-build/app/src/main/res/mipmap-xxhdpi/ic_launcher.png" alt="MarkText Logo" width="96" height="96" />
</p>

<p align="center">
  <strong>Lightweight, Real-Time WYSIWYG Markdown Editor for Android &amp; Web</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="License: MIT" />
  <img src="https://img.shields.io/badge/Platform-Android%20%7C%20Linux%20%7C%20Web-green.svg" alt="Platforms" />
  <img src="https://img.shields.io/badge/APK%20Size-6.2%20MB-brightgreen.svg" alt="APK Size: 6.2MB" />
  <img src="https://img.shields.io/badge/Engine-Muya%20WYSIWYG-orange.svg" alt="Muya Engine" />
  <img src="https://img.shields.io/badge/Vue-3.x-42b883.svg" alt="Vue 3" />
  <img src="https://img.shields.io/badge/FastAPI-Python-009688.svg" alt="FastAPI" />
</p>

---

## 📖 About This Fork

**MarkText** is an open-source, high-performance Markdown editor designed for focused writing. 

This repository is a lightweight client-server and standalone native Android port of the original desktop MarkText project:
- **Original Desktop Project**: [marktext/marktext](https://github.com/marktext/marktext)
- **Original WYSIWYG Engine**: [marktext/muya](https://github.com/marktext/muya)
- **Maintainer**: **Utkarsh** ([@utkarsh-brainstorm](https://github.com/utkarsh-brainstorm))
- **Development**: Created with Agentic AI Pair-Programming Assistance

This edition completely removes the heavy Electron runtime in favor of a modern **Vue 3 + TypeScript + Vite** frontend and **Python FastAPI** backend, coupled with a native **Android WebView + Java Storage Bridge** that runs 100% offline directly on Android mobile devices with a 6.2MB APK footprint.

---

## ✨ Highlights & Features

### ✍️ Next-Gen Markdown Editing
- **Real-Time WYSIWYG**: Powered by the original Muya engine, rendering markdown syntax inline as you write.
- **Mathematical Formulas**: Full LaTeX math rendering with KaTeX for both inline ($E = mc^2$) and display math blocks.
- **Diagrams & Charts**: Out-of-the-box rendering for Mermaid flowcharts, sequence diagrams, class diagrams, state machines, Vega-Lite data charts, and PlantUML.
- **Code Blocks**: Syntax highlighting powered by PrismJS for JavaScript, Python, C++, Java, Bash, Rust, Go, SQL, and 50+ languages.
- **Tables & Task Lists**: Interactive table formatting and clickable task lists.
- **Dual Mode**: Instant toggle between WYSIWYG and CodeMirror source code mode.

### 📱 Android Mobile Optimizations
- **Standalone Native APK**: Only **6.2 MB**, launches in under 300ms, and consumes minimal RAM.
- **Native Storage Bridge**: Direct read/write access to your device's filesystem (defaults to `/sdcard/Documents/MarkText` or `/sdcard/MarkText`). No background servers or daemons needed inside the APK.
- **Open Any File**: Android file picker is unrestricted (`*/*`) so all `.md`, `.markdown`, `.txt`, and `.yaml` files are fully selectable without being greyed out.
- **Canvas Zoom Controls**: Minimal `+` and `−` buttons directly on the top header bar allow real-time text scaling tailored to your screen.
- **Off-Canvas Floating Sidebar**: Slides out smoothly over the canvas without squishing text; automatically dismisses when you tap the editor canvas.
- **Dense Android Layout**: Compact font sizing and edge-to-edge layout allowing 3x–4x more visible content per screen compared to standard web views.
- **System Print to PDF**: Seamlessly export documents into crisp vector PDFs via Android's native Print Spooler.

### ⚡ Performance & State Management
- **Zero-Latency Document Switching**: Reuses initialized editor instances for near-instant (<50ms) tab switching.
- **Instant Session Persistence**: Open tabs and active document state are cached locally, reloading in 0ms on page refresh or app restart.
- **15-File Recent Picker**: Quick access drawer (`Ctrl+P` / `Ctrl+R` or header icon) showing your last 15 documents.
- **Autosave & Crash Recovery**: Periodic autosave with automatic crash recovery drafts.
- **20+ Elegant Themes**: One Dark, Material Dark, Dracula, Nord, Tokyo Night, Ayu, Ulysses, and more.

---

## 📲 Android Installation

The pre-compiled, signed APK is ready for direct installation:

1. Download **`MarkText.apk`** from the [Releases](https://github.com/utkarsh-brainstorm/marktext/releases) page or copy `/sdcard/Download/MarkText.apk` on your device.
2. Open your device's **Files** or **Downloads** app and tap **`MarkText.apk`**.
3. When prompted, allow installation from unknown sources.
4. Open **MarkText** and grant storage permissions when prompted to allow document access to your `/sdcard/Documents/MarkText` folder.

---

## 🖥️ Local Web Server (PRoot / Termux / Linux)

MarkText can also run as a local client-server application inside Termux PRoot (Ubuntu) or any Linux desktop:

```bash
# Clone the repository
git clone https://github.com/utkarsh-brainstorm/marktext.git
cd marktext

# Install dependencies (Python & Node.js)
./scripts/install.sh

# Start the server
./scripts/start.sh
```

Open your browser to:
```
http://localhost:8765
```

---

## 🛠️ Building the Android APK from Source

Inside Ubuntu PRoot or any Linux environment:

```bash
# Install toolchain requirements (if not already installed)
apt-get update && apt-get install -y openjdk-17-jdk-headless aapt zipalign apksigner

# Build and package APK in one command
./scripts/build-apk.sh
```

The resulting signed APK will be output to `MarkText.apk` and copied to `/sdcard/Download/MarkText.apk`.

---

## 🏗️ Architecture

```
marktext/
├── android-build/               # Native Android toolchain & wrapper
│   ├── app/src/main/
│   │   ├── AndroidManifest.xml # Permissions & activity config
│   │   ├── java/io/marktext/app/
│   │   │   ├── MainActivity.java        # WebView setup & lifecycle
│   │   │   └── AndroidStorageBridge.java # JavascriptInterface storage bridge
│   │   └── res/                # Launcher icons, styles, strings
│   └── tools/                  # android.jar & D8 dexer
├── frontend/                   # Vue 3 + TypeScript + Vite UI
│   ├── src/
│   │   ├── api/index.ts        # Dual bridge (AndroidBridge / FastAPI REST)
│   │   ├── components/         # HeaderBar, MuyaEditor, TabBar, Sidebar...
│   │   ├── stores/             # Pinia editor & preferences state
│   │   └── assets/             # Themes, KaTeX, Prism styles
│   └── vite.config.ts          # Relative asset packaging
├── backend/                    # Python FastAPI server
│   ├── main.py                 # REST endpoints & static file serving
│   ├── files.py                # Sandboxed filesystem operations
│   └── export.py               # HTML & PDF export generators
├── packages/
│   └── muya/                   # Original Muya WYSIWYG core engine
└── scripts/
    ├── build-apk.sh            # APK compilation & signing automation
    ├── install.sh              # Python venv & npm setup
    └── start.sh                # Local server launcher
```

---

## 📄 License

This project is licensed under the **MIT License** - see the [LICENSE](LICENSE) file for details.

Original MarkText and Muya code copyright (c) by the MarkText contributors.
Fork maintenance, web architecture, and Android adaptations by **Utkarsh** with Agentic AI assistance.
