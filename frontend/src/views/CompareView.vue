<script setup lang="ts">
import { computed, inject, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { useToast } from 'primevue/usetoast'
import Button from 'primevue/button'
import Select from 'primevue/select'
import Slider from 'primevue/slider'
import ToggleSwitch from 'primevue/toggleswitch'
import { ArrowLeftRight, GitCompareArrows, Upload } from 'lucide-vue-next'
import MatchPairingStage from '@/components/MatchPairingStage.vue'
import { fileToBase64, labApi } from '@/api/labApi'
import {
  defaultAugmentationConfig,
  type AugmentationConfig,
  type CompareResponse,
  type SampleSummaryDto
} from '@/types/lab'

const route = useRoute()
const toast = useToast()
const refreshOverview = inject<() => Promise<void>>('refreshOverview')

const samples = ref<SampleSummaryDto[]>([])
const probeSampleId = ref<number | null>(route.query.probeId ? Number(route.query.probeId) : null)
const candidateSampleId = ref<number | null>(
  route.query.candidateId ? Number(route.query.candidateId) : null
)
const probeUploadBase64 = ref<string | null>(null)
const probeUploadName = ref<string | null>(null)
const candidateUploadBase64 = ref<string | null>(null)
const candidateUploadName = ref<string | null>(null)

const threshold = ref<number>(40)
const saveExperiment = ref<boolean>(true)
const applyProbeAug = ref<boolean>(false)
const probeAug = ref<AugmentationConfig>(defaultAugmentationConfig())

const comparing = ref(false)
const result = ref<CompareResponse | null>(null)

const sampleOptions = computed(() =>
  samples.value.map((s) => ({
    label: `#${s.id} · ${s.label} (${s.datasetCode}${s.augmented ? ' · AUG' : ''})`,
    value: s.id
  }))
)

async function onUploadProbe(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (!file) return
  probeUploadBase64.value = await fileToBase64(file)
  probeUploadName.value = file.name
  probeSampleId.value = null
}

async function onUploadCandidate(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (!file) return
  candidateUploadBase64.value = await fileToBase64(file)
  candidateUploadName.value = file.name
  candidateSampleId.value = null
}

function swapSpecimens() {
  const tmpId = probeSampleId.value
  probeSampleId.value = candidateSampleId.value
  candidateSampleId.value = tmpId
  const tmpB64 = probeUploadBase64.value
  probeUploadBase64.value = candidateUploadBase64.value
  candidateUploadBase64.value = tmpB64
  const tmpName = probeUploadName.value
  probeUploadName.value = candidateUploadName.value
  candidateUploadName.value = tmpName
}

async function runCompare() {
  if (!probeSampleId.value && !probeUploadBase64.value) {
    toast.add({ severity: 'warn', summary: 'Falta sonda', detail: 'Selecciona o sube la huella sonda', life: 3000 })
    return
  }
  if (!candidateSampleId.value && !candidateUploadBase64.value) {
    toast.add({ severity: 'warn', summary: 'Falta candidata', detail: 'Selecciona o sube la huella candidata', life: 3000 })
    return
  }

  comparing.value = true
  try {
    result.value = await labApi.compareOneToOne({
      probeSampleId: probeSampleId.value,
      probeImageBase64: probeUploadBase64.value,
      probeAugmentation: applyProbeAug.value ? probeAug.value : null,
      candidateSampleId: candidateSampleId.value,
      candidateImageBase64: candidateUploadBase64.value,
      threshold: threshold.value,
      saveExperiment: saveExperiment.value
    })
    await refreshOverview?.()
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Error al comparar', detail: String((err as Error).message), life: 4500 })
  } finally {
    comparing.value = false
  }
}

onMounted(async () => {
  samples.value = await labApi.listSamples()
  if (samples.value.length >= 2) {
    if (!probeSampleId.value) probeSampleId.value = samples.value[0].id
    if (!candidateSampleId.value) {
      const sibling = samples.value.find((s) => s.id !== probeSampleId.value)
      candidateSampleId.value = sibling ? sibling.id : samples.value[0].id
    }
    await runCompare()
  }
})
</script>

<template>
  <div class="stack-20">
    <!-- Controls Panel -->
    <section class="lab-panel stack-16">
      <div class="compare-picker-grid">
        <div class="stack-12">
          <label class="field-label">Huella Sonda (Probe)</label>
          <Select
            v-model="probeSampleId"
            :options="sampleOptions"
            optionLabel="label"
            optionValue="value"
            filter
            size="small"
            placeholder="Seleccionar muestra SQLite"
            @update:modelValue="probeUploadBase64 = null; probeUploadName = null"
          />
          <label class="lab-file-btn">
            <Upload :size="14" :stroke-width="1.6" />
            <span>{{ probeUploadName || 'O subir imagen sonda local' }}</span>
            <input type="file" accept=".png,.jpg,.jpeg,.bmp,.tif,.tiff" @change="onUploadProbe" />
          </label>
        </div>

        <div style="display: flex; align-items: center; justify-content: center; padding-top: 22px">
          <Button severity="secondary" outlined size="small" @click="swapSpecimens" v-tooltip.top="'Intercambiar'">
            <template #icon><ArrowLeftRight :size="15" :stroke-width="1.6" /></template>
          </Button>
        </div>

        <div class="stack-12">
          <label class="field-label">Huella Candidata (Target)</label>
          <Select
            v-model="candidateSampleId"
            :options="sampleOptions"
            optionLabel="label"
            optionValue="value"
            filter
            size="small"
            placeholder="Seleccionar muestra SQLite"
            @update:modelValue="candidateUploadBase64 = null; candidateUploadName = null"
          />
          <label class="lab-file-btn">
            <Upload :size="14" :stroke-width="1.6" />
            <span>{{ candidateUploadName || 'O subir imagen candidata local' }}</span>
            <input type="file" accept=".png,.jpg,.jpeg,.bmp,.tif,.tiff" @change="onUploadCandidate" />
          </label>
        </div>
      </div>

      <!-- Optional on-the-fly probe augmentation -->
      <div class="row-between" style="padding-top: 12px; border-top: 1px solid var(--lab-border)">
        <div class="row-12">
          <div style="width: 210px">
            <div class="row-between" style="font-size: 12px; margin-bottom: 6px">
              <span style="color: var(--lab-text-secondary)">Umbral de decisión</span>
              <span class="mono">{{ threshold }}</span>
            </div>
            <Slider v-model="threshold" :min="0" :max="100" :step="1" />
          </div>

          <label class="row-8" style="font-size: 12px; color: var(--lab-text-secondary); cursor: pointer">
            <ToggleSwitch v-model="applyProbeAug" />
            <span>Transformar sonda al vuelo</span>
          </label>

          <label class="row-8" style="font-size: 12px; color: var(--lab-text-secondary); cursor: pointer">
            <ToggleSwitch v-model="saveExperiment" />
            <span>Guardar en historial</span>
          </label>
        </div>

        <Button label="Comparar 1:1" :loading="comparing" @click="runCompare">
          <template #icon><GitCompareArrows :size="15" :stroke-width="1.6" /></template>
        </Button>
      </div>

      <div v-if="applyProbeAug" class="quick-aug-bar">
        <div class="row-12">
          <div style="width: 200px">
            <div class="row-between" style="font-size: 12px; margin-bottom: 4px">
              <span>Rotación sonda</span>
              <span class="mono">{{ probeAug.rotationDegrees }}°</span>
            </div>
            <Slider v-model="probeAug.rotationDegrees" :min="-180" :max="180" :step="5" />
          </div>
          <label class="row-8" style="font-size: 12px; cursor: pointer">
            <ToggleSwitch v-model="probeAug.flipHorizontal" />
            <span>Espejo H</span>
          </label>
          <label class="row-8" style="font-size: 12px; cursor: pointer">
            <ToggleSwitch v-model="probeAug.flipVertical" />
            <span>Espejo V</span>
          </label>
          <label class="row-8" style="font-size: 12px; cursor: pointer">
            <ToggleSwitch v-model="probeAug.invertTone" />
            <span>Negativo</span>
          </label>
        </div>
      </div>
    </section>

    <!-- Results -->
    <template v-if="result">
      <!-- Verdict Header -->
      <section class="lab-stat-grid">
        <div class="lab-stat-card">
          <div class="lab-stat-label">Score SourceAFIS</div>
          <div class="lab-stat-value">{{ result.match.score.toFixed(2) }}</div>
          <div class="lab-stat-delta">
            <span class="lab-pill" :class="result.match.matched ? 'lab-pill-success' : 'lab-pill-danger'">
              {{ result.match.matched ? 'Coincidencia verificada' : 'Rechazada' }}
            </span>
          </div>
        </div>

        <div class="lab-stat-card">
          <div class="lab-stat-label">Minucias emparejadas</div>
          <div class="lab-stat-value">{{ result.match.matchedMinutiaeCount }}</div>
          <div class="lab-stat-delta">
            {{ (result.match.breakdown.minutiaFraction * 100).toFixed(1) }}% fracción media
          </div>
        </div>

        <div class="lab-stat-card">
          <div class="lab-stat-label">Relación de sujetos</div>
          <div class="lab-stat-value" style="font-size: 20px">
            {{ result.sameSubject ? 'Mismo sujeto' : 'Distinto / Ad-hoc' }}
          </div>
          <div class="lab-stat-delta">
            {{ result.probe.subjectCode || '—' }} vs {{ result.candidate.subjectCode || '—' }}
          </div>
        </div>

        <div class="lab-stat-card">
          <div class="lab-stat-label">Latencia de cruce</div>
          <div class="lab-stat-value">{{ result.match.durationMs }} ms</div>
          <div class="lab-stat-delta">
            {{ result.match.treeEdges.length }} aristas árbol · {{ result.match.supportEdges.length }} soporte
          </div>
        </div>
      </section>

      <!-- Dual Canvas Pairing Visualizer -->
      <MatchPairingStage
        :probe="result.probe"
        :candidate="result.candidate"
        :match="result.match"
      />

      <!-- SourceAFIS Internal Score Breakdown -->
      <section class="lab-panel">
        <div class="lab-panel-header">
          <div>
            <h2 class="lab-panel-title">Desglose interno de puntuación (SourceAFIS Transparency)</h2>
            <p class="lab-panel-subtitle">Componentes exactos de ScoringData calculados sobre el grafo de emparejamiento</p>
          </div>
        </div>

        <div class="breakdown-grid mono">
          <div class="bd-item">
            <span class="bd-k">Conteo minucias</span>
            <span class="bd-v">{{ result.match.breakdown.minutiaCount }} ({{ result.match.breakdown.minutiaScore.toFixed(2) }} pts)</span>
          </div>
          <div class="bd-item">
            <span class="bd-k">Fracción sonda / cand.</span>
            <span class="bd-v">
              {{ (result.match.breakdown.minutiaFractionInProbe * 100).toFixed(1) }}% /
              {{ (result.match.breakdown.minutiaFractionInCandidate * 100).toFixed(1) }}%
            </span>
          </div>
          <div class="bd-item">
            <span class="bd-k">Score fracción</span>
            <span class="bd-v">{{ result.match.breakdown.minutiaFractionScore.toFixed(2) }} pts</span>
          </div>
          <div class="bd-item">
            <span class="bd-k">Aristas soporte</span>
            <span class="bd-v">{{ result.match.breakdown.edgeCount }} ({{ result.match.breakdown.edgeScore.toFixed(2) }} pts)</span>
          </div>
          <div class="bd-item">
            <span class="bd-k">Minucias soportadas</span>
            <span class="bd-v">{{ result.match.breakdown.supportedMinutiaCount }} ({{ result.match.breakdown.supportedMinutiaScore.toFixed(2) }} pts)</span>
          </div>
          <div class="bd-item">
            <span class="bd-k">Coincidencia de tipo</span>
            <span class="bd-v">{{ result.match.breakdown.minutiaTypeHits }} hits ({{ result.match.breakdown.minutiaTypeScore.toFixed(2) }} pts)</span>
          </div>
          <div class="bd-item">
            <span class="bd-k">Precisión distancia</span>
            <span class="bd-v">{{ result.match.breakdown.distanceAccuracyScore.toFixed(2) }} pts</span>
          </div>
          <div class="bd-item">
            <span class="bd-k">Precisión angular</span>
            <span class="bd-v">{{ result.match.breakdown.angleAccuracyScore.toFixed(2) }} pts</span>
          </div>
          <div class="bd-item">
            <span class="bd-k">Total / Shaped score</span>
            <span class="bd-v" style="color: var(--lab-accent)">
              {{ result.match.breakdown.totalScore.toFixed(2) }} → {{ result.match.breakdown.shapedScore.toFixed(2) }}
            </span>
          </div>
        </div>
      </section>
    </template>
  </div>
</template>

<style scoped>
.compare-picker-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 56px minmax(0, 1fr);
  gap: 12px;
  align-items: start;
}

.field-label {
  display: block;
  font-size: 12px;
  font-weight: 500;
  color: var(--lab-text-secondary);
}

.mini-file {
  font-size: 12px;
  color: var(--lab-text-secondary);
}

.quick-aug-bar {
  padding: 12px;
  border-radius: var(--lab-radius-control);
  background: var(--lab-surface-subtle);
  border: 1px solid var(--lab-border);
}

.breakdown-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.bd-item {
  padding: 10px 12px;
  border-radius: 8px;
  background: var(--lab-surface-subtle);
  border: 1px solid var(--lab-border);
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.bd-k {
  font-size: 11px;
  color: var(--lab-text-muted);
}

.bd-v {
  font-size: 13px;
  font-weight: 500;
  color: var(--lab-text);
}

@media (max-width: 900px) {
  .compare-picker-grid,
  .breakdown-grid {
    grid-template-columns: 1fr;
  }
}
</style>
