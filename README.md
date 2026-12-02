# MarkText (v2.0.1)

<p align="center">
  <img src="android-build/app/src/main/res/mipmap-xxhdpi/ic_launcher.png" alt="MarkText Logo" width="96" height="96" />
</p>

<p align="center">
  <strong>Lightweight, Real-Time WYSIWYG Markdown Editor for Android &amp; Web</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Version-2.0.1-blue.svg" alt="Version: 2.0.1" />
  <img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="License: MIT" />
  <img src="https://img.shields.io/badge/Platform-Android%20%7C%20Linux%20%7C%20Web-green.svg" alt="Platforms" />
  <img src="https://img.shields.io/badge/Engine-Muya%20WYSIWYG-orange.svg" alt="Muya Engine" />
  <img src="https://img.shields.io/badge/Vue-3.x-42b883.svg" alt="Vue 3" />
  <img src="https://img.shields.io/badge/FastAPI-Python-009688.svg" alt="FastAPI" />
</p>

---

## 📖 Overview

**MarkText v2.0.1** is a redesigned, fast client-server and standalone native Android fork of [marktext/marktext](https://github.com/marktext/marktext) powered by the original [Muya](https://github.com/marktext/muya) WYSIWYG engine, fitted cleanly edge-to-edge across phones, tablets, and desktop screens.

Maintained by **Utkarsh Yadav** ([@utkarsh-brainstorm](https://github.com/utkarsh-brainstorm)).

---

## ✨ What's New & Core Capabilities

### ✍️ WYSIWYG & Source Editing
- **Real-Time WYSIWYG Canvas**: Muya engine with inline & display KaTeX math formulas (`1.03em` baseline-locked rendering), GitHub Alerts, task lists, footnotes, diagrams (Mermaid, Vega-Lite, PlantUML, Flowchart, Sequence), and horizontally scrollable responsive tables.
- **Crisp Syntax-Highlighted Code Blocks**: Clean non-overlapping line-number gutters matched with dark/light PrismJS stylesheets and an always-accessible top-right Copy button backed by native Android clipboard integration.
- **Quick Format Bar**: Collapsible mobile-first accessory bar (`H1`, `H2`, **B**, *I*, `</>`, `$x$`, `$$`, `{ }`, `☑`, `•`, `❝`, `⊞`, `🔗`, `Rich / Source`).
- **Source Code Mode**: CodeMirror editor synchronized seamlessly with all themes.

### 📱 Native Android Integration
- **"Open with MarkText" Support**: Tap any `.md`, `.markdown`, `.mdown`, `.mkd`, `.mmd`, `.mdtxt`, `.mdtext`, or `.txt` file in Android Files, Downloads, WhatsApp, Telegram, or Drive and choose **MarkText** to open and save edits.
- **Direct MD & PDF Sharing**: Export to HTML / Markdown / Print-to-PDF or share directly to any Android app as `.md` or generated paginated `.pdf`.
- **Validated File Imports**: Strict Markdown & plain-text validation with binary byte checks protects against corrupted/unsupported imports.
- **Touch-Accessible Custom Scrollbar**: Wide 32px touch rail with a smooth visual pill thumb and live scroll HUD percentage + heading indicator.
- **Edge-to-Edge Adaptive Chrome**: Status and navigation bars dynamically adapt across all **31 dark & light themes**.

### ⚡ Workspace, Search & Crash Recovery
- **Infinite-Depth Workspace Tree**: Recursive file explorer with touch-accessible rename, delete, and folder creation actions.
- **Live Debounced Search**: Instant workspace-wide line matching with one-tap jump-to-line.
- **15-File Recent Switcher & Autosave**: Automatic recovery snapshots keep unsaved drafts safe across sessions.

---

## 📲 Android Installation

1. Download **`MarkText.apk`** from the [Releases](https://github.com/utkarsh-brainstorm/marktext/releases) page or `/sdcard/Download/MarkText.apk`.
2. Open **MarkText.apk** and confirm installation.
3. Tap any `.md` file on your phone -> **Open with** -> **MarkText**.

---

## 🖥️ Local Web Server (Linux / Termux PRoot)

```bash
git clone https://github.com/utkarsh-brainstorm/marktext.git
cd marktext
./scripts/install.sh
./scripts/start.sh
```

Then visit `http://127.0.0.1:8765`.

---

## 🛠️ Building Android APK from Source

```bash
apt-get update && apt-get install -y openjdk-17-jdk-headless aapt zipalign apksigner
cd frontend && npm run build && cd ..
bash scripts/build-apk.sh
```

The aligned & signed APK is written to `MarkText.apk` and copied to `/sdcard/Download/MarkText.apk`.

---

## 📄 License

Licensed under the **MIT License** — see [LICENSE](LICENSE).
