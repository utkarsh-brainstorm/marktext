<template>
  <div
    v-if="isScrollable"
    ref="trackRef"
    class="accessible-scrollbar-rail"
    :class="{ dragging: isDragging, active: isRecentlyScrolled || isDragging }"
    role="scrollbar"
    aria-orientation="vertical"
    :aria-valuenow="scrollPercent"
    aria-valuemin="0"
    aria-valuemax="100"
    aria-label="Document scrollbar"
    @pointerdown="onTrackPointerDown"
    @pointermove="onPointerMove"
    @pointerup="onPointerUp"
    @pointercancel="onPointerUp"
  >
    <!-- Floating Scroll Position HUD when scrubbing -->
    <Transition name="hud-fade">
      <div
        v-if="isDragging"
        class="scroll-hud-pill"
        :style="{ top: `${Math.max(12, thumbTop + thumbHeight / 2 - 16)}px` }"
      >
        <span class="scroll-pct">{{ scrollPercent }}%</span>
        <span v-if="activeHeadingLabel" class="scroll-heading">{{ activeHeadingLabel }}</span>
      </div>
    </Transition>

    <!-- Visual pill thumb centered inside the wide 32px touch rail -->
    <div
      class="accessible-scrollbar-thumb"
      :style="{
        height: `${thumbHeight}px`,
        transform: `translateY(${thumbTop}px)`
      }"
      @pointerdown.stop="onThumbPointerDown"
    />
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount, nextTick, watch } from 'vue'

const props = defineProps<{
  containerSelector: string
  watchKey?: string | number | boolean
}>()

const trackRef = ref<HTMLElement | null>(null)
const isScrollable = ref(false)
const isDragging = ref(false)
const isRecentlyScrolled = ref(false)
const thumbHeight = ref(48)
const thumbTop = ref(0)
const scrollPercent = ref(0)
const activeHeadingLabel = ref('')

let scrollEl: HTMLElement | null = null
let resizeObserver: ResizeObserver | null = null
let mutationObserver: MutationObserver | null = null
let idleTimer: any = null
let dragStartY = 0
let dragStartScrollTop = 0
let rafId: number | null = null

function findScrollTarget(): HTMLElement | null {
  const candidates = props.containerSelector.split(',').map((s) => s.trim())
  for (const sel of candidates) {
    const el = document.querySelector(sel) as HTMLElement | null
    if (el) return el
  }
  return null
}

function measureHeadingAtScroll(target: HTMLElement) {
  const headings = target.querySelectorAll('h1, h2, h3')
  if (!headings.length) {
    activeHeadingLabel.value = ''
    return
  }
  const rectTop = target.getBoundingClientRect().top + 48
  let current = ''
  for (let i = 0; i < headings.length; i++) {
    const h = headings[i] as HTMLElement
    if (h.getBoundingClientRect().top <= rectTop) {
      current = (h.textContent || '').replace(/^#+\s*/, '').trim()
    } else {
      break
    }
  }
  activeHeadingLabel.value = current.length > 28 ? current.slice(0, 28) + '…' : current
}

function updateMetrics() {
  if (!scrollEl || !scrollEl.isConnected) {
    attachToTarget()
    return
  }

  const clientH = scrollEl.clientHeight
  const scrollH = scrollEl.scrollHeight
  const maxScroll = scrollH - clientH

  if (maxScroll <= 6 || clientH <= 0) {
    isScrollable.value = false
    thumbTop.value = 0
    scrollPercent.value = 0
    return
  }

  isScrollable.value = true

  nextTick(() => {
    const trackH = trackRef.value ? trackRef.value.clientHeight : Math.max(80, clientH - 12)
    const rawThumbH = (clientH / scrollH) * trackH
    // Accessible minimum touch height of 46px
    const clampedThumbH = Math.max(46, Math.min(trackH * 0.8, rawThumbH))
    thumbHeight.value = clampedThumbH

    const currentScroll = scrollEl ? scrollEl.scrollTop : 0
    const ratio = Math.min(1, Math.max(0, currentScroll / maxScroll))
    const maxThumbTravel = Math.max(0, trackH - clampedThumbH)
    thumbTop.value = ratio * maxThumbTravel
    scrollPercent.value = Math.round(ratio * 100)
  })
}

function scheduleMetricsUpdate() {
  if (rafId !== null) return
  rafId = requestAnimationFrame(() => {
    rafId = null
    updateMetrics()
  })
}

function onScroll() {
  isRecentlyScrolled.value = true
  if (idleTimer) clearTimeout(idleTimer)
  idleTimer = setTimeout(() => {
    isRecentlyScrolled.value = false
  }, 1400)
  scheduleMetricsUpdate()
}

function onThumbPointerDown(e: PointerEvent) {
  if (!scrollEl) return
  e.preventDefault()
  isDragging.value = true
  dragStartY = e.clientY
  dragStartScrollTop = scrollEl.scrollTop
  measureHeadingAtScroll(scrollEl)
  trackRef.value?.setPointerCapture?.(e.pointerId)
}

function onTrackPointerDown(e: PointerEvent) {
  if (!scrollEl || !trackRef.value) return
  e.preventDefault()
  const rect = trackRef.value.getBoundingClientRect()
  const clickY = e.clientY - rect.top
  const trackH = rect.height
  const maxThumbTravel = Math.max(1, trackH - thumbHeight.value)
  const targetThumbTop = Math.min(maxThumbTravel, Math.max(0, clickY - thumbHeight.value / 2))
  const ratio = targetThumbTop / maxThumbTravel
  const maxScroll = Math.max(0, scrollEl.scrollHeight - scrollEl.clientHeight)
  scrollEl.scrollTop = ratio * maxScroll

  isDragging.value = true
  dragStartY = e.clientY
  dragStartScrollTop = scrollEl.scrollTop
  measureHeadingAtScroll(scrollEl)
  trackRef.value.setPointerCapture?.(e.pointerId)
  updateMetrics()
}

function onPointerMove(e: PointerEvent) {
  if (!isDragging.value || !scrollEl || !trackRef.value) return
  e.preventDefault()
  const trackH = trackRef.value.clientHeight
  const maxThumbTravel = Math.max(1, trackH - thumbHeight.value)
  const maxScroll = Math.max(0, scrollEl.scrollHeight - scrollEl.clientHeight)
  const deltaY = e.clientY - dragStartY
  const deltaScroll = (deltaY / maxThumbTravel) * maxScroll
  scrollEl.scrollTop = Math.min(maxScroll, Math.max(0, dragStartScrollTop + deltaScroll))
  measureHeadingAtScroll(scrollEl)
  scheduleMetricsUpdate()
}

function onPointerUp(e: PointerEvent) {
  if (!isDragging.value) return
  isDragging.value = false
  try {
    trackRef.value?.releasePointerCapture?.(e.pointerId)
  } catch {}
}

function detach() {
  if (scrollEl) {
    scrollEl.removeEventListener('scroll', onScroll)
  }
  resizeObserver?.disconnect()
  resizeObserver = null
  mutationObserver?.disconnect()
  mutationObserver = null
  scrollEl = null
}

function attachToTarget() {
  detach()
  const target = findScrollTarget()
  if (!target) {
    isScrollable.value = false
    return
  }
  scrollEl = target
  scrollEl.addEventListener('scroll', onScroll, { passive: true })

  if (typeof ResizeObserver !== 'undefined') {
    resizeObserver = new ResizeObserver(() => scheduleMetricsUpdate())
    resizeObserver.observe(scrollEl)
    if (scrollEl.firstElementChild) {
      resizeObserver.observe(scrollEl.firstElementChild)
    }
  }

  if (typeof MutationObserver !== 'undefined') {
    mutationObserver = new MutationObserver(() => scheduleMetricsUpdate())
    mutationObserver.observe(scrollEl, { childList: true, subtree: true, characterData: true })
  }

  updateMetrics()
}

watch(
  () => props.watchKey,
  () => {
    setTimeout(attachToTarget, 60)
  }
)

onMounted(() => {
  setTimeout(attachToTarget, 80)
  window.addEventListener('resize', scheduleMetricsUpdate, { passive: true })
})

onBeforeUnmount(() => {
  detach()
  window.removeEventListener('resize', scheduleMetricsUpdate)
  if (idleTimer) clearTimeout(idleTimer)
  if (rafId !== null) cancelAnimationFrame(rafId)
})
</script>

<style scoped>
/* Wide 32px invisible touch zone on right edge, keeping visual bar slim & accessible */
.accessible-scrollbar-rail {
  position: absolute;
  top: 4px;
  right: 0;
  bottom: 4px;
  width: 32px;
  z-index: 45;
  touch-action: none;
  user-select: none;
  cursor: pointer;
}

.accessible-scrollbar-thumb {
  position: absolute;
  top: 0;
  right: 4px;
  width: 7px;
  border-radius: 999px;
  background-color: var(--editorColor50, rgba(128, 128, 128, 0.5));
  opacity: 0.42;
  transition: width 0.16s ease, opacity 0.2s ease, background-color 0.16s ease, right 0.16s ease;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.25);
  pointer-events: auto;
}

.accessible-scrollbar-rail:hover .accessible-scrollbar-thumb,
.accessible-scrollbar-rail.active .accessible-scrollbar-thumb {
  opacity: 0.78;
  width: 9px;
  right: 3px;
}

.accessible-scrollbar-rail.dragging .accessible-scrollbar-thumb {
  opacity: 1;
  width: 12px;
  right: 3px;
  background-color: var(--themeColor, #4d78cc);
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.35);
}

.scroll-hud-pill {
  position: absolute;
  right: 26px;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  max-width: 210px;
  padding: 5px 11px;
  border-radius: 999px;
  background: var(--floatBgColor, #21252b);
  color: var(--editorColor, #abb2bf);
  border: 1px solid var(--borderColor, rgba(128, 128, 128, 0.25));
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.28);
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
  pointer-events: none;
}

.scroll-pct {
  color: var(--themeColor, #4d78cc);
  font-variant-numeric: tabular-nums;
}

.scroll-heading {
  overflow: hidden;
  text-overflow: ellipsis;
  font-weight: 500;
  opacity: 0.88;
}

.hud-fade-enter-active,
.hud-fade-leave-active {
  transition: opacity 0.15s ease, transform 0.15s ease;
}

.hud-fade-enter-from,
.hud-fade-leave-to {
  opacity: 0;
  transform: translateX(6px);
}
</style>
