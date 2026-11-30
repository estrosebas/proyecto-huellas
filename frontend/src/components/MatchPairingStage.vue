<script setup lang="ts">
import { computed, ref } from 'vue'
import type { CompareSpecimen, DetailedMatchResult, MinutiaPoint } from '@/types/lab'

const props = defineProps<{
  probe: CompareSpecimen
  candidate: CompareSpecimen
  match: DetailedMatchResult
}>()

const showCorrespondenceLines = ref(true)
const showTreeEdges = ref(true)
const showSupportEdges = ref(false)
const showUnmatched = ref(true)
const hoveredPairIdx = ref<number | null>(null)

const STAGE_W = 960
const STAGE_H = 440
const PAD = 20
const GAP = 72
const BOX_W = (STAGE_W - PAD * 2 - GAP) / 2
const BOX_H = STAGE_H - PAD * 2

interface BoxTransform {
  x: number
  y: number
  w: number
  h: number
  scaleX: number
  scaleY: number
}

function fitBox(imgW: number, imgH: number, tplW: number, tplH: number, boxX: number): BoxTransform {
  const safeW = Math.max(1, imgW)
  const safeH = Math.max(1, imgH)
  const scale = Math.min(BOX_W / safeW, BOX_H / safeH)
  const drawW = safeW * scale
  const drawH = safeH * scale
  const drawX = boxX + (BOX_W - drawW) / 2
  const drawY = PAD + (BOX_H - drawH) / 2
  return {
    x: drawX,
    y: drawY,
    w: drawW,
    h: drawH,
    scaleX: drawW / Math.max(1, tplW || safeW),
    scaleY: drawH / Math.max(1, tplH || safeH)
  }
}

const leftBox = computed(() =>
  fitBox(
    props.probe.imageWidth,
    props.probe.imageHeight,
    props.probe.templateWidth,
    props.probe.templateHeight,
    PAD
  )
)

const rightBox = computed(() =>
  fitBox(
    props.candidate.imageWidth,
    props.candidate.imageHeight,
    props.candidate.templateWidth,
    props.candidate.templateHeight,
    PAD + BOX_W + GAP
  )
)

const probeMap = computed(() => {
  const m = new Map<number, MinutiaPoint>()
  props.probe.minutiae.forEach((pt) => m.set(pt.index, pt))
  return m
})

const candMap = computed(() => {
  const m = new Map<number, MinutiaPoint>()
  props.candidate.minutiae.forEach((pt) => m.set(pt.index, pt))
  return m
})

const matchedProbeSet = computed(() => new Set(props.match.pairs.map((p) => p.probeIndex)))
const matchedCandSet = computed(() => new Set(props.match.pairs.map((p) => p.candidateIndex)))

function pPos(idx: number) {
  const pt = probeMap.value.get(idx)
  if (!pt) return null
  return {
    x: leftBox.value.x + pt.x * leftBox.value.scaleX,
    y: leftBox.value.y + pt.y * leftBox.value.scaleY,
    pt
  }
}

function cPos(idx: number) {
  const pt = candMap.value.get(idx)
  if (!pt) return null
  return {
    x: rightBox.value.x + pt.x * rightBox.value.scaleX,
    y: rightBox.value.y + pt.y * rightBox.value.scaleY,
    pt
  }
}

const renderedPairs = computed(() =>
  props.match.pairs
    .map((pair, i) => {
      const a = pPos(pair.probeIndex)
      const b = cPos(pair.candidateIndex)
      if (!a || !b) return null
      return { idx: i, pair, a, b }
    })
    .filter((v): v is NonNullable<typeof v> => v !== null)
)
</script>

<template>
  <div class="pair-shell">
    <div class="reticle-bar">
      <div class="row-12">
        <span>Sonda: <strong style="color: #f8fafc">{{ probe.label }}</strong> ({{ probe.minutiaCount }} min)</span>
        <span>vs</span>
        <span>Candidata: <strong style="color: #f8fafc">{{ candidate.label }}</strong> ({{ candidate.minutiaCount }} min)</span>
      </div>
      <div class="reticle-coords">
        Score {{ match.score.toFixed(2) }} · {{ match.matchedMinutiaeCount }} pares · {{ match.durationMs }} ms
      </div>
    </div>

    <div class="pair-toolbar">
      <div class="row-8" style="gap: 6px">
        <button
          type="button"
          class="fp-chip"
          :class="{ active: showCorrespondenceLines }"
          @click="showCorrespondenceLines = !showCorrespondenceLines"
        >
          Líneas de cruce ({{ renderedPairs.length }})
        </button>
        <button
          type="button"
          class="fp-chip"
          :class="{ active: showTreeEdges }"
          @click="showTreeEdges = !showTreeEdges"
        >
          Árbol AFIS ({{ match.treeEdges.length }})
        </button>
        <button
          type="button"
          class="fp-chip"
          :class="{ active: showSupportEdges }"
          @click="showSupportEdges = !showSupportEdges"
        >
          Aristas soporte ({{ match.supportEdges.length }})
        </button>
        <button
          type="button"
          class="fp-chip"
          :class="{ active: showUnmatched }"
          @click="showUnmatched = !showUnmatched"
        >
          Minucias no emparejadas
        </button>
      </div>
      <div class="mono" style="font-size: 11px; color: #94a3b8">
        <template v-if="hoveredPairIdx !== null && renderedPairs[hoveredPairIdx]">
          Par #{{ hoveredPairIdx + 1 }}: P[{{ renderedPairs[hoveredPairIdx].pair.probeIndex }}] ↔ C[{{ renderedPairs[hoveredPairIdx].pair.candidateIndex }}]
        </template>
        <template v-else>
          Pasa el cursor sobre un par para resaltarlo
        </template>
      </div>
    </div>

    <div class="pair-stage">
      <svg :viewBox="`0 0 ${STAGE_W} ${STAGE_H}`" class="pair-svg">
        <!-- Subtle frame separators -->
        <rect
          :x="leftBox.x"
          :y="leftBox.y"
          :width="leftBox.w"
          :height="leftBox.h"
          fill="#06090f"
          stroke="rgba(255,255,255,0.12)"
          stroke-width="1"
        />
        <rect
          :x="rightBox.x"
          :y="rightBox.y"
          :width="rightBox.w"
          :height="rightBox.h"
          fill="#06090f"
          stroke="rgba(255,255,255,0.12)"
          stroke-width="1"
        />

        <!-- Images -->
        <image
          :href="probe.imageUrlOrDataUrl"
          :x="leftBox.x"
          :y="leftBox.y"
          :width="leftBox.w"
          :height="leftBox.h"
          preserveAspectRatio="none"
        />
        <image
          :href="candidate.imageUrlOrDataUrl"
          :x="rightBox.x"
          :y="rightBox.y"
          :width="rightBox.w"
          :height="rightBox.h"
          preserveAspectRatio="none"
        />

        <!-- Support edges inside each fingerprint -->
        <g v-if="showSupportEdges">
          <template v-for="(edge, idx) in match.supportEdges" :key="'sup-' + idx">
            <line
              v-if="pPos(edge.probeFrom) && pPos(edge.probeTo)"
              :x1="pPos(edge.probeFrom)!.x"
              :y1="pPos(edge.probeFrom)!.y"
              :x2="pPos(edge.probeTo)!.x"
              :y2="pPos(edge.probeTo)!.y"
              stroke="#38bdf8"
              stroke-width="1"
              stroke-dasharray="3 2"
              opacity="0.45"
            />
            <line
              v-if="cPos(edge.candidateFrom) && cPos(edge.candidateTo)"
              :x1="cPos(edge.candidateFrom)!.x"
              :y1="cPos(edge.candidateFrom)!.y"
              :x2="cPos(edge.candidateTo)!.x"
              :y2="cPos(edge.candidateTo)!.y"
              stroke="#38bdf8"
              stroke-width="1"
              stroke-dasharray="3 2"
              opacity="0.45"
            />
          </template>
        </g>

        <!-- Spanning tree edges inside each fingerprint -->
        <g v-if="showTreeEdges">
          <template v-for="(edge, idx) in match.treeEdges" :key="'tree-' + idx">
            <line
              v-if="pPos(edge.probeFrom) && pPos(edge.probeTo)"
              :x1="pPos(edge.probeFrom)!.x"
              :y1="pPos(edge.probeFrom)!.y"
              :x2="pPos(edge.probeTo)!.x"
              :y2="pPos(edge.probeTo)!.y"
              stroke="#2dd4bf"
              stroke-width="1.6"
              opacity="0.72"
            />
            <line
              v-if="cPos(edge.candidateFrom) && cPos(edge.candidateTo)"
              :x1="cPos(edge.candidateFrom)!.x"
              :y1="cPos(edge.candidateFrom)!.y"
              :x2="cPos(edge.candidateTo)!.x"
              :y2="cPos(edge.candidateTo)!.y"
              stroke="#2dd4bf"
              stroke-width="1.6"
              opacity="0.72"
            />
          </template>
        </g>

        <!-- Unmatched minutiae -->
        <g v-if="showUnmatched">
          <circle
            v-for="pt in probe.minutiae.filter((m) => !matchedProbeSet.has(m.index))"
            :key="'pu-' + pt.index"
            :cx="leftBox.x + pt.x * leftBox.scaleX"
            :cy="leftBox.y + pt.y * leftBox.scaleY"
            r="2.6"
            fill="none"
            :stroke="pt.type === 'ENDING' ? '#fb7185' : '#94a3b8'"
            stroke-width="1"
            opacity="0.32"
          />
          <circle
            v-for="pt in candidate.minutiae.filter((m) => !matchedCandSet.has(m.index))"
            :key="'cu-' + pt.index"
            :cx="rightBox.x + pt.x * rightBox.scaleX"
            :cy="rightBox.y + pt.y * rightBox.scaleY"
            r="2.6"
            fill="none"
            :stroke="pt.type === 'ENDING' ? '#fb7185' : '#94a3b8'"
            stroke-width="1"
            opacity="0.32"
          />
        </g>

        <!-- Cross-fingerprint correspondence lines -->
        <g v-if="showCorrespondenceLines">
          <line
            v-for="item in renderedPairs"
            :key="'line-' + item.idx"
            :x1="item.a.x"
            :y1="item.a.y"
            :x2="item.b.x"
            :y2="item.b.y"
            :stroke="item.pair.root ? '#f59e0b' : '#2dd4bf'"
            :stroke-width="hoveredPairIdx === item.idx ? 2.6 : item.pair.root ? 2.0 : 1.15"
            :opacity="
              hoveredPairIdx === null
                ? item.pair.root
                  ? 0.92
                  : 0.42
                : hoveredPairIdx === item.idx
                  ? 1
                  : 0.12
            "
            style="cursor: pointer"
            @mouseenter="hoveredPairIdx = item.idx"
            @mouseleave="hoveredPairIdx = null"
          />
        </g>

        <!-- Matched minutia endpoints -->
        <g
          v-for="item in renderedPairs"
          :key="'node-' + item.idx"
          style="cursor: pointer"
          @mouseenter="hoveredPairIdx = item.idx"
          @mouseleave="hoveredPairIdx = null"
        >
          <circle
            :cx="item.a.x"
            :cy="item.a.y"
            :r="item.pair.root ? 6 : hoveredPairIdx === item.idx ? 5.5 : 4"
            :fill="item.pair.root ? 'rgba(245, 158, 11, 0.25)' : 'rgba(45, 212, 191, 0.2)'"
            :stroke="item.pair.root ? '#f59e0b' : '#2dd4bf'"
            :stroke-width="item.pair.root || hoveredPairIdx === item.idx ? 2.2 : 1.6"
          />
          <circle
            :cx="item.b.x"
            :cy="item.b.y"
            :r="item.pair.root ? 6 : hoveredPairIdx === item.idx ? 5.5 : 4"
            :fill="item.pair.root ? 'rgba(245, 158, 11, 0.25)' : 'rgba(45, 212, 191, 0.2)'"
            :stroke="item.pair.root ? '#f59e0b' : '#2dd4bf'"
            :stroke-width="item.pair.root || hoveredPairIdx === item.idx ? 2.2 : 1.6"
          />
        </g>
      </svg>
    </div>
  </div>
</template>

<style scoped>
.pair-shell {
  border: 1px solid var(--lab-border-strong);
  border-radius: var(--lab-radius-card);
  overflow: hidden;
  background: var(--lab-stage);
}

.pair-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  padding: 8px 12px;
  background: #10151d;
  border-bottom: 1px solid rgba(255, 255, 255, 0.07);
}

.fp-chip {
  background: rgba(255, 255, 255, 0.06);
  color: #cbd5e1;
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 6px;
  padding: 3px 9px;
  font-size: 11px;
  cursor: pointer;
}

.fp-chip.active {
  background: rgba(20, 184, 166, 0.22);
  border-color: rgba(45, 212, 191, 0.55);
  color: #5eead4;
}

.pair-stage {
  padding: 8px;
}

.pair-svg {
  width: 100%;
  height: auto;
  display: block;
}
</style>
