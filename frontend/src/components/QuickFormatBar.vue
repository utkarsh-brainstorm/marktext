<template>
  <div v-if="preferencesStore.settings.showFormatBar && editorStore.activeTab" class="quick-format-bar">
    <!-- Left sticky mode switch -->
    <button
      class="fmt-mode-btn"
      :class="{ source: preferencesStore.settings.sourceCodeMode }"
      title="Switch WYSIWYG / Source Mode"
      @pointerdown.prevent="preferencesStore.toggleSourceCodeMode()"
    >
      {{ preferencesStore.settings.sourceCodeMode ? 'Source' : 'Rich' }}
    </button>

    <div class="fmt-divider" />

    <!-- Horizontally scrollable touch formatting chips -->
    <div class="fmt-scroll-strip">
      <button class="fmt-btn" title="Heading 1" @pointerdown.prevent="$emit('block', 'heading 1', '# ')">
        H1
      </button>
      <button class="fmt-btn" title="Heading 2" @pointerdown.prevent="$emit('block', 'heading 2', '## ')">
        H2
      </button>
      <button class="fmt-btn fmt-bold" title="Bold" @pointerdown.prevent="$emit('format', 'strong', '**', '**')">
        B
      </button>
      <button class="fmt-btn fmt-italic" title="Italic" @pointerdown.prevent="$emit('format', 'em', '*', '*')">
        I
      </button>
      <button class="fmt-btn fmt-code" title="Inline Code" @pointerdown.prevent="$emit('format', 'inline_code', '`', '`')">
        &lt;/&gt;
      </button>
      <button class="fmt-btn" title="Inline Math" @pointerdown.prevent="$emit('format', 'inline_math', '$', '$')">
        $x$
      </button>
      <button class="fmt-btn" title="Math Block" @pointerdown.prevent="$emit('block', 'mathblock', '$$\n')">
        $$
      </button>
      <button class="fmt-btn" title="Code Block" @pointerdown.prevent="$emit('block', 'pre', '```\n')">
        { }
      </button>
      <button class="fmt-btn" title="Task List" @pointerdown.prevent="$emit('block', 'ul-task', '- [ ] ')">
        ☑
      </button>
      <button class="fmt-btn" title="Bullet List" @pointerdown.prevent="$emit('block', 'ul-bullet', '- ')">
        •
      </button>
      <button class="fmt-btn" title="Blockquote" @pointerdown.prevent="$emit('block', 'blockquote', '> ')">
        ❝
      </button>
      <button class="fmt-btn" title="Table" @pointerdown.prevent="$emit('block', 'table', '| Col 1 | Col 2 |\n| :--- | :--- |\n| | |\n')">
        ⊞
      </button>
      <button class="fmt-btn" title="Link" @pointerdown.prevent="$emit('format', 'link', '[', '](url)')">
        🔗
      </button>
    </div>

    <div class="fmt-divider" />

    <!-- Right status / hide toggle -->
    <button
      class="fmt-close-btn"
      title="Hide Quick Format Bar"
      aria-label="Hide format bar"
      @pointerdown.prevent="preferencesStore.toggleFormatBar()"
    >
      ⌄
    </button>
  </div>
</template>

<script setup lang="ts">
import { usePreferencesStore } from '@/stores/preferences'
import { useEditorStore } from '@/stores/editor'

defineEmits<{
  (e: 'format', muyaType: string, mdBefore: string, mdAfter: string): void
  (e: 'block', muyaType: string, mdPrefix: string): void
}>()

const preferencesStore = usePreferencesStore()
const editorStore = useEditorStore()
</script>

<style scoped>
.quick-format-bar {
  display: flex;
  align-items: center;
  width: 100%;
  min-width: 0;
  height: 44px;
  padding: 0 8px;
  background-color: var(--titleBarBgColor, #24282f);
  border-top: 1px solid var(--borderColor, rgba(255, 255, 255, 0.1));
  box-sizing: border-box;
  gap: 6px;
  flex-shrink: 0;
  z-index: 90;
  user-select: none;
}

.fmt-mode-btn {
  height: 30px;
  padding: 0 10px;
  border-radius: 8px;
  border: 1px solid var(--borderColor, rgba(128, 128, 128, 0.25));
  background: var(--tabHoverBgColor, rgba(128, 128, 128, 0.12));
  color: var(--editorColor, #abb2bf);
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  flex-shrink: 0;
  transition: all 0.14s ease;
}

.fmt-mode-btn.source {
  background: color-mix(in srgb, var(--primaryColor, #4d78cc) 22%, transparent);
  color: var(--primaryColor, #4d78cc);
  border-color: var(--primaryColor, #4d78cc);
}

.fmt-divider {
  width: 1px;
  height: 20px;
  background-color: var(--borderColor, rgba(128, 128, 128, 0.2));
  flex-shrink: 0;
}

.fmt-scroll-strip {
  display: flex;
  align-items: center;
  gap: 5px;
  flex: 1;
  min-width: 0;
  overflow-x: auto;
  scrollbar-width: none;
  -webkit-overflow-scrolling: touch;
  padding: 2px 0;
}

.fmt-scroll-strip::-webkit-scrollbar {
  display: none;
}

.fmt-btn {
  min-width: 34px;
  height: 32px;
  padding: 0 8px;
  border-radius: 8px;
  border: none;
  background: transparent;
  color: var(--editorColor, #abb2bf);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  transition: background-color 0.12s ease, transform 0.1s ease;
  -webkit-tap-highlight-color: transparent;
}

.fmt-btn:active {
  transform: scale(0.92);
  background-color: color-mix(in srgb, var(--primaryColor, #4d78cc) 22%, transparent);
  color: var(--primaryColor, #4d78cc);
}

.fmt-btn:hover {
  background-color: var(--tabHoverBgColor, rgba(128, 128, 128, 0.16));
}

.fmt-bold {
  font-weight: 800;
}

.fmt-italic {
  font-style: italic;
  font-family: Georgia, serif;
}

.fmt-code {
  font-family: monospace;
  font-size: 12px;
}

.fmt-close-btn {
  width: 30px;
  height: 30px;
  border-radius: 8px;
  border: none;
  background: transparent;
  color: var(--editorColor50, #888);
  font-size: 18px;
  line-height: 1;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  flex-shrink: 0;
}

.fmt-close-btn:hover {
  background-color: var(--tabHoverBgColor);
  color: var(--editorColor);
}
</style>
