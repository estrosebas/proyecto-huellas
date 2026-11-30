<script setup lang="ts">
import { computed } from 'vue'
import type { HistogramBin, SweepItemResult, ThresholdPoint } from '@/types/lab'

const props = defineProps<{
  mode: 'sweep' | 'histogram' | 'curve'
  sweepItems?: SweepItemResult[]
  threshold?: number
  histogram?: HistogramBin[]
  curve?: ThresholdPoint[]
  eerThreshold?: number
  eerPct?: number
}>()

const maxSweepScore = computed(() => {
  const scores = (props.sweepItems || []).map((i) => i.score)
  return Math.max(60, props.threshold || 40, ...scores)
})

const maxHistCount = computed(() => {
  const vals = (props.histogram || []).flatMap((b) => [b.genuineCount, b.impostorCount])
  return Math.max(1, ...vals)
})

const curvePointsFar = computed(() => {
  const pts = props.curve || []
  if (pts.length === 0) return ''
  return pts
    .map((p) => {
      const x = 44 + (p.threshold / 100) * 520
      const y = 196 - (Math.min(100, p.farPct) / 100) * 168
      return `${x.toFixed(1)},${y.toFixed(1)}`
    })
    .join(' ')
})

const curvePointsFrr = computed(() => {
  const pts = props.curve || []
  if (pts.length === 0) return ''
  return pts
    .map((p) => {
      const x = 44 + (p.threshold / 100) * 520
      const y = 196 - (Math.min(100, p.frrPct) / 100) * 168
      return `${x.toFixed(1)},${y.toFixed(1)}`
    })
    .join(' ')
})
</script>

<template>
  <!-- Horizontal Bar Chart for Augmentation Stress Sweep -->
  <div v-if="mode === 'sweep' && sweepItems" class="chart-wrap">
    <div class="sweep-bars">
      <div v-for="item in sweepItems" :key="item.presetCode" class="sweep-row">
        <div class="sweep-label" :title="item.summary">
          <span>{{ item.presetName }}</span>
          <span class="mono sweep-sub">{{ item.summary }}</span>
        </div>
        <div class="sweep-track">
          <div
            class="sweep-threshold-line"
            :style="{ left: `${Math.min(100, ((threshold || 40) / maxSweepScore) * 100)}%` }"
          />
          <div
            class="sweep-fill"
            :class="item.matched ? 'fill-pass' : 'fill-fail'"
            :style="{ width: `${Math.min(100, (item.score / maxSweepScore) * 100)}%` }"
          />
        </div>
        <div class="sweep-score mono" :class="item.matched ? 'text-pass' : 'text-fail'">
          {{ item.score.toFixed(1) }}
        </div>
      </div>
    </div>
    <div class="chart-footnote mono">
      Línea vertical discontinua = umbral activo ({{ (threshold || 40).toFixed(0) }})
    </div>
  </div>

  <!-- Score Distribution Histogram (Genuine vs Impostor) -->
  <div v-else-if="mode === 'histogram' && histogram" class="chart-wrap">
    <svg viewBox="0 0 600 228" class="chart-svg">
      <line x1="42" y1="190" x2="584" y2="190" stroke="var(--lab-border-strong)" stroke-width="1" />
      <g v-for="(bin, idx) in histogram" :key="bin.rangeLabel">
        <rect
          :x="48 + idx * 53"
          :y="190 - (bin.genuineCount / maxHistCount) * 155"
          width="20"
          :height="(bin.genuineCount / maxHistCount) * 155"
          rx="3"
          fill="var(--lab-accent)"
        />
        <rect
          :x="70 + idx * 53"
          :y="190 - (bin.impostorCount / maxHistCount) * 155"
          width="20"
          :height="(bin.impostorCount / maxHistCount) * 155"
          rx="3"
          fill="var(--lab-danger)"
          opacity="0.72"
        />
        <text
          :x="69 + idx * 53"
          y="208"
          text-anchor="middle"
          font-size="10"
          fill="var(--lab-text-muted)"
          font-family="IBM Plex Mono, monospace"
        >
          {{ bin.rangeLabel }}
        </text>
      </g>
    </svg>
    <div class="row-12 chart-footnote mono">
      <span><i class="dot dot-accent" /> Genuinos (mismo dedo)</span>
      <span><i class="dot dot-danger" /> Impostores (dedos distintos)</span>
    </div>
  </div>

  <!-- FAR / FRR Curve across Thresholds -->
  <div v-else-if="mode === 'curve' && curve" class="chart-wrap">
    <svg viewBox="0 0 600 228" class="chart-svg">
      <!-- Horizontal grid -->
      <g v-for="pct in [0, 25, 50, 75, 100]" :key="pct">
        <line
          x1="44"
          :y1="196 - (pct / 100) * 168"
          x2="564"
          :y2="196 - (pct / 100) * 168"
          stroke="var(--lab-border)"
          stroke-width="1"
        />
        <text
          x="36"
          :y="200 - (pct / 100) * 168"
          text-anchor="end"
          font-size="10"
          fill="var(--lab-text-muted)"
          font-family="IBM Plex Mono, monospace"
        >
          {{ pct }}%
        </text>
      </g>

      <!-- X ticks -->
      <g v-for="t in [0, 20, 40, 60, 80, 100]" :key="t">
        <text
          :x="44 + (t / 100) * 520"
          y="214"
          text-anchor="middle"
          font-size="10"
          fill="var(--lab-text-muted)"
          font-family="IBM Plex Mono, monospace"
        >
          {{ t }}
        </text>
      </g>

      <!-- Active Threshold Marker -->
      <line
        v-if="threshold !== undefined"
        :x1="44 + (Math.min(100, threshold) / 100) * 520"
        y1="24"
        :x2="44 + (Math.min(100, threshold) / 100) * 520"
        y2="196"
        stroke="var(--lab-warning)"
        stroke-width="1.4"
        stroke-dasharray="4 3"
      />

      <!-- FAR curve -->
      <polyline
        fill="none"
        stroke="var(--lab-danger)"
        stroke-width="2.2"
        :points="curvePointsFar"
      />

      <!-- FRR curve -->
      <polyline
        fill="none"
        stroke="var(--lab-accent)"
        stroke-width="2.2"
        :points="curvePointsFrr"
      />

      <!-- EER point -->
      <circle
        v-if="eerThreshold !== undefined && eerPct !== undefined"
        :cx="44 + (Math.min(100, eerThreshold) / 100) * 520"
        :cy="196 - (Math.min(100, eerPct) / 100) * 168"
        r="5"
        fill="var(--lab-warning)"
        stroke="var(--lab-surface)"
        stroke-width="2"
      />
    </svg>
    <div class="row-12 chart-footnote mono">
      <span><i class="dot dot-danger" /> FAR % (falsos positivos)</span>
      <span><i class="dot dot-accent" /> FRR % (falsos rechazos)</span>
      <span v-if="eerPct !== undefined"><i class="dot dot-warn" /> EER {{ eerPct.toFixed(1) }}% @ umbral {{ eerThreshold }}</span>
    </div>
  </div>
</template>

<style scoped>
.chart-wrap {
  width: 100%;
}

.chart-svg {
  width: 100%;
  height: auto;
  display: block;
}

.chart-footnote {
  margin-top: 8px;
  font-size: 11px;
  color: var(--lab-text-muted);
}

.sweep-bars {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.sweep-row {
  display: grid;
  grid-template-columns: 210px minmax(0, 1fr) 56px;
  align-items: center;
  gap: 12px;
}

.sweep-label {
  display: flex;
  flex-direction: column;
  font-size: 12px;
  font-weight: 500;
  color: var(--lab-text);
  overflow: hidden;
}

.sweep-sub {
  font-size: 10px;
  color: var(--lab-text-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.sweep-track {
  position: relative;
  height: 16px;
  background: var(--lab-surface-subtle);
  border-radius: 4px;
  overflow: hidden;
}

.sweep-threshold-line {
  position: absolute;
  top: 0;
  bottom: 0;
  width: 1.5px;
  border-left: 1.5px dashed var(--lab-warning);
  z-index: 2;
}

.sweep-fill {
  height: 100%;
  border-radius: 4px;
  transition: width 180ms cubic-bezier(0.2, 0.8, 0.2, 1);
}

.fill-pass {
  background: var(--lab-accent);
}

.fill-fail {
  background: var(--lab-danger);
  opacity: 0.78;
}

.sweep-score {
  text-align: right;
  font-size: 12px;
  font-weight: 500;
}

.text-pass {
  color: var(--lab-success);
}

.text-fail {
  color: var(--lab-danger);
}

.dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  margin-right: 4px;
}

.dot-accent {
  background: var(--lab-accent);
}

.dot-danger {
  background: var(--lab-danger);
}

.dot-warn {
  background: var(--lab-warning);
}
</style>
