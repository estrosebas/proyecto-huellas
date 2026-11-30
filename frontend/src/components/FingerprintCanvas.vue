<script setup lang="ts">
import { computed, ref } from 'vue'
import type { MinutiaPoint } from '@/types/lab'

const props = withDefaults(
  defineProps<{
    imageSrc: string
    imageWidth: number
    imageHeight: number
    templateWidth?: number
    templateHeight?: number
    dpi?: number
    minutiae?: MinutiaPoint[]
    matchedIndices?: number[]
    rootIndex?: number | null
    label?: string
    layers?: Record<string, string> | null
    maxHeight?: number
    compact?: boolean
  }>(),
  {
    templateWidth: 0,
    templateHeight: 0,
    dpi: 500,
    minutiae: () => [],
    matchedIndices: () => [],
    rootIndex: null,
    label: '',
    layers: null,
    maxHeight: 380,
    compact: false
  }
)

const showMinutiae = ref(true)
const showVectors = ref(true)
const showLabels = ref(false)
const activeLayer = ref<string>('original')
const zoom = ref(1)
const hovered = ref<MinutiaPoint | null>(null)

const effectiveWidth = computed(() => Math.max(1, props.imageWidth || 300))
const effectiveHeight = computed(() => Math.max(1, props.imageHeight || 300))
const tplW = computed(() => Math.max(1, props.templateWidth || effectiveWidth.value))
const tplH = computed(() => Math.max(1, props.templateHeight || effectiveHeight.value))

const displayBox = computed(() => {
  const maxH = Math.max(180, props.maxHeight - 24)
  const maxW = 460
  const scale = Math.min(maxW / effectiveWidth.value, maxH / effectiveHeight.value)
  return {
    w: Math.max(120, Math.round(effectiveWidth.value * scale)),
    h: Math.max(120, Math.round(effectiveHeight.value * scale))
  }
})

const activeImageSrc = computed(() => {
  if (activeLayer.value !== 'original' && props.layers && props.layers[activeLayer.value]) {
    return props.layers[activeLayer.value]
  }
  return props.imageSrc
})

const availableLayers = computed(() => {
  const opts: { key: string; label: string }[] = [{ key: 'original', label: 'Original' }]
  if (!props.layers) return opts
  const map: Record<string, string> = {
    'equalized-image': 'Ecualizada',
    'binarized-image': 'Binarizada',
    'filtered-binary-image': 'Binaria filtrada',
    'inner-mask': 'Máscara'
  }
  for (const [k, label] of Object.entries(map)) {
    if (props.layers[k]) {
      opts.push({ key: k, label })
    }
  }
  return opts
})

const matchedSet = computed(() => new Set(props.matchedIndices))

function mapX(mx: number): number {
  return (mx / tplW.value) * effectiveWidth.value
}

function mapY(my: number): number {
  return (my / tplH.value) * effectiveHeight.value
}

function vectorEnd(m: MinutiaPoint): { x2: number; y2: number } {
  const len = Math.max(10, Math.min(18, effectiveWidth.value * 0.038))
  const x1 = mapX(m.x)
  const y1 = mapY(m.y)
  return {
    x2: x1 + Math.cos(m.directionRad) * len,
    y2: y1 + Math.sin(m.directionRad) * len
  }
}

const endingCount = computed(() => props.minutiae.filter((m) => m.type === 'ENDING').length)
const bifurcationCount = computed(() => props.minutiae.filter((m) => m.type === 'BIFURCATION').length)
</script>

<template>
  <div class="fp-canvas-shell">
    <div class="reticle-bar">
      <div class="row-8" style="gap: 8px">
        <span v-if="label" style="color: #f8fafc; font-weight: 500">{{ label }}</span>
        <span>{{ Math.round(dpi) }} DPI · {{ effectiveWidth }}×{{ effectiveHeight }} px</span>
        <span>· {{ minutiae.length }} min ({{ endingCount }}E / {{ bifurcationCount }}B)</span>
      </div>
      <div class="reticle-coords">
        <template v-if="hovered">
          #{{ hovered.index }} {{ hovered.type === 'ENDING' ? 'END' : 'BIF' }} ({{ hovered.x }}, {{ hovered.y }}) · {{ hovered.directionDeg.toFixed(1) }}°
        </template>
        <template v-else>
          Retícula lista
        </template>
      </div>
    </div>

    <div v-if="!compact" class="fp-toolbar">
      <div class="row-8" style="gap: 6px">
        <button
          type="button"
          class="fp-chip"
          :class="{ active: showMinutiae }"
          @click="showMinutiae = !showMinutiae"
        >
          Minucias
        </button>
        <button
          type="button"
          class="fp-chip"
          :class="{ active: showVectors }"
          :disabled="!showMinutiae"
          @click="showVectors = !showVectors"
        >
          Vectores
        </button>
        <button
          type="button"
          class="fp-chip"
          :class="{ active: showLabels }"
          :disabled="!showMinutiae"
          @click="showLabels = !showLabels"
        >
          Índices
        </button>
      </div>

      <div class="row-8" style="gap: 6px">
        <template v-if="availableLayers.length > 1">
          <button
            v-for="layer in availableLayers"
            :key="layer.key"
            type="button"
            class="fp-chip"
            :class="{ active: activeLayer === layer.key }"
            @click="activeLayer = layer.key"
          >
            {{ layer.label }}
          </button>
        </template>
        <div class="fp-zoom-group">
          <button
            v-for="z in [1, 1.5, 2]"
            :key="z"
            type="button"
            class="fp-chip"
            :class="{ active: zoom === z }"
            @click="zoom = z"
          >
            {{ z }}×
          </button>
        </div>
      </div>
    </div>

    <div class="fp-stage" :style="{ maxHeight: `${maxHeight}px` }">
      <div class="fp-stage-inner" :style="{ transform: `scale(${zoom})`, transformOrigin: 'center center' }">
        <svg
          :viewBox="`0 0 ${effectiveWidth} ${effectiveHeight}`"
          :width="displayBox.w"
          :height="displayBox.h"
          class="fp-svg"
        >
          <image
            :href="activeImageSrc"
            x="0"
            y="0"
            :width="effectiveWidth"
            :height="effectiveHeight"
            preserveAspectRatio="xMidYMid meet"
          />

          <g v-if="showMinutiae && minutiae.length > 0">
            <g
              v-for="m in minutiae"
              :key="m.index"
              class="fp-minutia"
              @mouseenter="hovered = m"
              @mouseleave="hovered = null"
            >
              <line
                v-if="showVectors"
                :x1="mapX(m.x)"
                :y1="mapY(m.y)"
                :x2="vectorEnd(m).x2"
                :y2="vectorEnd(m).y2"
                :stroke="
                  rootIndex === m.index
                    ? '#f59e0b'
                    : m.type === 'ENDING'
                      ? '#fb7185'
                      : '#2dd4bf'
                "
                :stroke-width="matchedSet.has(m.index) || rootIndex === m.index ? 2.1 : 1.3"
                :opacity="matchedSet.size > 0 && !matchedSet.has(m.index) ? 0.35 : 0.92"
              />

              <circle
                v-if="m.type === 'ENDING'"
                :cx="mapX(m.x)"
                :cy="mapY(m.y)"
                :r="rootIndex === m.index ? 6.5 : matchedSet.has(m.index) ? 5 : 3.8"
                fill="none"
                :stroke="rootIndex === m.index ? '#f59e0b' : '#fb7185'"
                :stroke-width="rootIndex === m.index ? 2.4 : 1.7"
                :opacity="matchedSet.size > 0 && !matchedSet.has(m.index) ? 0.35 : 0.96"
              />

              <rect
                v-else
                :x="mapX(m.x) - (rootIndex === m.index ? 5.5 : 3.8)"
                :y="mapY(m.y) - (rootIndex === m.index ? 5.5 : 3.8)"
                :width="rootIndex === m.index ? 11 : 7.6"
                :height="rootIndex === m.index ? 11 : 7.6"
                fill="none"
                :stroke="rootIndex === m.index ? '#f59e0b' : '#2dd4bf'"
                :stroke-width="rootIndex === m.index ? 2.4 : 1.7"
                :opacity="matchedSet.size > 0 && !matchedSet.has(m.index) ? 0.35 : 0.96"
              />

              <text
                v-if="showLabels"
                :x="mapX(m.x) + 6"
                :y="mapY(m.y) - 5"
                fill="#f8fafc"
                font-size="9"
                font-family="IBM Plex Mono, monospace"
              >
                {{ m.index }}
              </text>
            </g>
          </g>
        </svg>
      </div>
    </div>

    <div class="fp-legend">
      <span class="fp-legend-item">
        <span class="fp-swatch fp-swatch-end" /> Terminación ({{ endingCount }})
      </span>
      <span class="fp-legend-item">
        <span class="fp-swatch fp-swatch-bif" /> Bifurcación ({{ bifurcationCount }})
      </span>
      <span v-if="matchedSet.size > 0" class="fp-legend-item">
        <span class="fp-swatch fp-swatch-root" /> Emparejadas ({{ matchedSet.size }})
      </span>
    </div>
  </div>
</template>

<style scoped>
.fp-canvas-shell {
  border: 1px solid var(--lab-border-strong);
  border-radius: var(--lab-radius-card);
  overflow: hidden;
  background: var(--lab-stage);
}

.fp-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  padding: 8px 12px;
  background: #10151d;
  border-bottom: 1px solid rgba(255, 255, 255, 0.07);
}

.fp-zoom-group {
  display: inline-flex;
  gap: 4px;
}

.fp-chip {
  background: rgba(255, 255, 255, 0.06);
  color: #cbd5e1;
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 6px;
  padding: 3px 9px;
  font-size: 11px;
  font-family: var(--lab-font-sans);
  cursor: pointer;
  transition: background-color 120ms ease, border-color 120ms ease, color 120ms ease;
}

.fp-chip:hover:not(:disabled) {
  background: rgba(255, 255, 255, 0.12);
  color: #ffffff;
}

.fp-chip.active {
  background: rgba(20, 184, 166, 0.22);
  border-color: rgba(45, 212, 191, 0.55);
  color: #5eead4;
}

.fp-chip:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.fp-stage {
  overflow: auto;
  display: grid;
  place-items: center;
  padding: 12px;
  min-height: 240px;
}

.fp-stage-inner {
  transition: transform 150ms cubic-bezier(0.2, 0.8, 0.2, 1);
  display: grid;
  place-items: center;
}

.fp-svg {
  display: block;
  max-width: 100%;
  height: auto;
}

.fp-minutia {
  cursor: crosshair;
}

.fp-legend {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  padding: 8px 12px;
  background: #10151d;
  border-top: 1px solid rgba(255, 255, 255, 0.07);
  font-size: 11px;
  color: #94a3b8;
  font-family: var(--lab-font-mono);
}

.fp-legend-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.fp-swatch {
  width: 9px;
  height: 9px;
  display: inline-block;
  border: 1.8px solid currentColor;
}

.fp-swatch-end {
  border-radius: 50%;
  color: #fb7185;
}

.fp-swatch-bif {
  border-radius: 2px;
  color: #2dd4bf;
}

.fp-swatch-root {
  border-radius: 50%;
  color: #f59e0b;
}
</style>
