<script setup lang="ts">
import { computed, inject, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useToast } from 'primevue/usetoast'
import Button from 'primevue/button'
import Select from 'primevue/select'
import Slider from 'primevue/slider'
import ToggleSwitch from 'primevue/toggleswitch'
import InputText from 'primevue/inputtext'
import InputNumber from 'primevue/inputnumber'
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import {
  FlaskConical,
  GitCompareArrows,
  RotateCcw,
  Save,
  Search
} from 'lucide-vue-next'
import FingerprintCanvas from '@/components/FingerprintCanvas.vue'
import MatchPairingStage from '@/components/MatchPairingStage.vue'
import ScoreCharts from '@/components/ScoreCharts.vue'
import { labApi } from '@/api/labApi'
import {
  defaultAugmentationConfig,
  type AugmentationConfig,
  type AugmentationPreset,
  type AugmentationPreviewResponse,
  type AugmentationSweepResponse,
  type CompareSpecimen,
  type SampleSummaryDto
} from '@/types/lab'

const route = useRoute()
const router = useRouter()
const toast = useToast()
const refreshOverview = inject<() => Promise<void>>('refreshOverview')

const samples = ref<SampleSummaryDto[]>([])
const presets = ref<AugmentationPreset[]>([])
const selectedSampleId = ref<number | null>(
  route.query.sampleId ? Number(route.query.sampleId) : null
)

const config = ref<AugmentationConfig>(defaultAugmentationConfig())
const dpi = ref<number>(500)
const threshold = ref<number>(40)
const customLabel = ref<string>('')
const viewMode = ref<'split' | 'pairing'>('split')

const preview = ref<AugmentationPreviewResponse | null>(null)
const loadingPreview = ref(false)
const saving = ref(false)
const lastSavedId = ref<number | null>(null)

// Stress Sweep
const sweepResult = ref<AugmentationSweepResponse | null>(null)
const runningSweep = ref(false)
const saveSweepVariants = ref(false)

let debounceTimer: ReturnType<typeof setTimeout> | null = null

const sampleOptions = computed(() =>
  samples.value.map((s) => ({
    label: `#${s.id} · ${s.label} (${s.datasetCode})`,
    value: s.id
  }))
)

const pairingProbe = computed<CompareSpecimen | null>(() => {
  if (!preview.value) return null
  const m = preview.value.originalMetrics
  return {
    sampleId: preview.value.sourceSampleId,
    label: `${preview.value.sourceLabel} (Original)`,
    subjectCode: null,
    datasetCode: 'orig',
    augmented: false,
    augmentationSummary: null,
    imageWidth: m.imageWidth,
    imageHeight: m.imageHeight,
    templateWidth: m.templateWidth,
    templateHeight: m.templateHeight,
    dpi: m.dpi,
    minutiaCount: m.minutiaCount,
    endingCount: m.endingCount,
    bifurcationCount: m.bifurcationCount,
    imageUrlOrDataUrl: preview.value.originalImageDataUrl,
    minutiae: m.minutiae
  }
})

const pairingAugmented = computed<CompareSpecimen | null>(() => {
  if (!preview.value) return null
  const m = preview.value.augmentedMetrics
  return {
    sampleId: null,
    label: `Aumentada [${preview.value.summary}]`,
    subjectCode: null,
    datasetCode: 'aug',
    augmented: true,
    augmentationSummary: preview.value.summary,
    imageWidth: m.imageWidth,
    imageHeight: m.imageHeight,
    templateWidth: m.templateWidth,
    templateHeight: m.templateHeight,
    dpi: m.dpi,
    minutiaCount: m.minutiaCount,
    endingCount: m.endingCount,
    bifurcationCount: m.bifurcationCount,
    imageUrlOrDataUrl: preview.value.augmentedImageDataUrl,
    minutiae: m.minutiae
  }
})

async function runPreview() {
  if (!selectedSampleId.value) return
  loadingPreview.value = true
  try {
    preview.value = await labApi.previewAugmentation({
      sampleId: selectedSampleId.value,
      dpi: dpi.value,
      threshold: threshold.value,
      config: config.value
    })
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Error en preview', detail: String((err as Error).message), life: 4000 })
  } finally {
    loadingPreview.value = false
  }
}

function schedulePreview() {
  if (debounceTimer) clearTimeout(debounceTimer)
  debounceTimer = setTimeout(() => {
    runPreview()
  }, 160)
}

function applyPreset(preset: AugmentationPreset) {
  config.value = { ...preset.config }
  runPreview()
}

function resetConfig() {
  config.value = defaultAugmentationConfig()
  runPreview()
}

async function saveVariant() {
  if (!selectedSampleId.value) return
  saving.value = true
  try {
    const res = await labApi.saveAugmentedVariant({
      sampleId: selectedSampleId.value,
      customLabel: customLabel.value || null,
      dpi: dpi.value,
      threshold: threshold.value,
      config: config.value
    })
    lastSavedId.value = res.savedSample.summary.id
    customLabel.value = ''
    toast.add({
      severity: 'success',
      summary: 'Variante guardada en SQLite',
      detail: `${res.savedSample.summary.label} (Score ${res.matchAgainstOriginal.score.toFixed(1)})`,
      life: 4500
    })
    samples.value = await labApi.listSamples()
    await refreshOverview?.()
  } catch (err) {
    toast.add({ severity: 'error', summary: 'No se pudo guardar', detail: String((err as Error).message), life: 4000 })
  } finally {
    saving.value = false
  }
}

async function runStressSweep() {
  if (!selectedSampleId.value) return
  runningSweep.value = true
  try {
    sweepResult.value = await labApi.runAugmentationSweep({
      sampleId: selectedSampleId.value,
      threshold: threshold.value,
      saveVariants: saveSweepVariants.value
    })
    toast.add({
      severity: 'success',
      summary: 'Barrido de estrés completado',
      detail: `${sweepResult.value.passedCount}/${sweepResult.value.totalPresets} superaron umbral ${threshold.value}`,
      life: 4500
    })
    if (saveSweepVariants.value) {
      samples.value = await labApi.listSamples()
    }
    await refreshOverview?.()
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Error en barrido', detail: String((err as Error).message), life: 4000 })
  } finally {
    runningSweep.value = false
  }
}

watch(config, schedulePreview, { deep: true })
watch([dpi, threshold], schedulePreview)
watch(selectedSampleId, (id) => {
  const found = samples.value.find((s) => s.id === id)
  if (found) dpi.value = Math.round(found.dpi)
  sweepResult.value = null
  runPreview()
})

onMounted(async () => {
  const [sampleList, presetList] = await Promise.all([
    labApi.listSamples(),
    labApi.getAugmentationPresets()
  ])
  samples.value = sampleList
  presets.value = presetList
  if (!selectedSampleId.value && sampleList.length > 0) {
    const firstOrig = sampleList.find((s) => !s.augmented) || sampleList[0]
    selectedSampleId.value = firstOrig.id
  } else if (selectedSampleId.value) {
    runPreview()
  }
})
</script>

<template>
  <div class="stack-20">
    <div class="grid-sidebar-split">
      <!-- Left Workbench Controls -->
      <aside class="lab-panel stack-16">
        <div class="row-between">
          <div>
            <h2 class="lab-panel-title">Pipeline de augmentación</h2>
            <p class="lab-panel-subtitle">Transforma la huella y evalúa en vivo con SourceAFIS</p>
          </div>
          <Button size="small" severity="secondary" text @click="resetConfig" v-tooltip.top="'Restablecer'">
            <template #icon><RotateCcw :size="15" :stroke-width="1.6" /></template>
          </Button>
        </div>

        <div>
          <label class="ctrl-label">Huella base</label>
          <Select
            v-model="selectedSampleId"
            :options="sampleOptions"
            optionLabel="label"
            optionValue="value"
            filter
            size="small"
            style="width: 100%"
            placeholder="Selecciona una muestra"
          />
        </div>

        <!-- Presets -->
        <div>
          <div class="ctrl-label">Presets rápidos</div>
          <div class="preset-chips">
            <button
              v-for="p in presets"
              :key="p.code"
              type="button"
              class="preset-btn"
              :title="p.description"
              @click="applyPreset(p)"
            >
              {{ p.name }}
            </button>
          </div>
        </div>

        <!-- Geometry -->
        <div class="ctrl-section">
          <div class="ctrl-heading">Geometría y simetría</div>

          <div class="slider-row">
            <div class="row-between">
              <span class="ctrl-name">Rotación</span>
              <span class="mono ctrl-val">{{ config.rotationDegrees }}°</span>
            </div>
            <Slider v-model="config.rotationDegrees" :min="-180" :max="180" :step="1" />
            <div class="row-8" style="gap: 4px; margin-top: 6px">
              <button
                v-for="deg in [-45, -15, 0, 15, 45, 90, 180, 270]"
                :key="deg"
                type="button"
                class="mini-deg"
                :class="{ active: config.rotationDegrees === deg }"
                @click="config.rotationDegrees = deg"
              >
                {{ deg }}°
              </button>
            </div>
          </div>

          <div class="toggle-grid">
            <label class="toggle-row">
              <span>Espejo horizontal (flipH)</span>
              <ToggleSwitch v-model="config.flipHorizontal" />
            </label>
            <label class="toggle-row">
              <span>Espejo vertical (flipV)</span>
              <ToggleSwitch v-model="config.flipVertical" />
            </label>
            <label class="toggle-row">
              <span>Invertir tonos (negativo)</span>
              <ToggleSwitch v-model="config.invertTone" />
            </label>
            <label class="toggle-row">
              <span>Mantener tamaño lienzo</span>
              <ToggleSwitch v-model="config.preserveCanvasSize" />
            </label>
          </div>
        </div>

        <!-- Optical / Sensor Degradation -->
        <div class="ctrl-section">
          <div class="ctrl-heading">Degradación óptica y sensor</div>

          <div class="slider-row">
            <div class="row-between">
              <span class="ctrl-name">Brillo</span>
              <span class="mono ctrl-val">{{ config.brightnessDelta }}</span>
            </div>
            <Slider v-model="config.brightnessDelta" :min="-80" :max="80" :step="2" />
          </div>

          <div class="slider-row">
            <div class="row-between">
              <span class="ctrl-name">Contraste</span>
              <span class="mono ctrl-val">{{ config.contrastFactor.toFixed(2) }}×</span>
            </div>
            <Slider v-model="config.contrastFactor" :min="0.4" :max="2.4" :step="0.05" />
          </div>

          <div class="slider-row">
            <div class="row-between">
              <span class="ctrl-name">Desenfoque gaussiano</span>
              <span class="mono ctrl-val">{{ config.blurRadius.toFixed(1) }} px</span>
            </div>
            <Slider v-model="config.blurRadius" :min="0" :max="4.0" :step="0.2" />
          </div>

          <div class="slider-row">
            <div class="row-between">
              <span class="ctrl-name">Ruido sensor (σ)</span>
              <span class="mono ctrl-val">{{ config.noiseSigma }}</span>
            </div>
            <Slider v-model="config.noiseSigma" :min="0" :max="50" :step="2" />
          </div>

          <div class="slider-row">
            <div class="row-between">
              <span class="ctrl-name">Presión / humedad (seco ↔ húmedo)</span>
              <span class="mono ctrl-val">{{ config.ridgeMorphology > 0 ? `+${config.ridgeMorphology}` : config.ridgeMorphology }}</span>
            </div>
            <Slider v-model="config.ridgeMorphology" :min="-2" :max="2" :step="1" />
          </div>

          <div class="slider-row">
            <div class="row-between">
              <span class="ctrl-name">Recorte parcial</span>
              <span class="mono ctrl-val">{{ config.cropPercent }}%</span>
            </div>
            <Slider v-model="config.cropPercent" :min="0" :max="40" :step="2" />
          </div>

          <div class="slider-row">
            <div class="row-between">
              <span class="ctrl-name">Oclusión / cicatriz</span>
              <span class="mono ctrl-val">{{ config.occlusionPercent }}%</span>
            </div>
            <Slider v-model="config.occlusionPercent" :min="0" :max="40" :step="2" />
          </div>

          <div class="slider-row">
            <div class="row-between">
              <span class="ctrl-name">Escala (desajuste DPI)</span>
              <span class="mono ctrl-val">{{ config.scaleFactor.toFixed(2) }}×</span>
            </div>
            <Slider v-model="config.scaleFactor" :min="0.75" :max="1.3" :step="0.02" />
          </div>
        </div>

        <!-- Extraction / Save Controls -->
        <div class="ctrl-section">
          <div class="grid-2" style="gap: 10px">
            <div>
              <label class="ctrl-label">DPI</label>
              <InputNumber v-model="dpi" :min="150" :max="1200" size="small" style="width: 100%" />
            </div>
            <div>
              <label class="ctrl-label">Umbral</label>
              <InputNumber v-model="threshold" :min="0" :max="100" size="small" style="width: 100%" />
            </div>
          </div>

          <div>
            <label class="ctrl-label">Etiqueta opcional</label>
            <InputText
              v-model="customLabel"
              size="small"
              placeholder="Automática según transformaciones"
              style="width: 100%"
            />
          </div>

          <Button
            label="Guardar variante en SQLite"
            :loading="saving"
            :disabled="!selectedSampleId"
            style="width: 100%"
            @click="saveVariant"
          >
            <template #icon><Save :size="15" :stroke-width="1.6" /></template>
          </Button>

          <div v-if="lastSavedId" class="row-8" style="justify-content: space-between">
            <Button
              size="small"
              severity="secondary"
              outlined
              label="Probar en 1:N"
              style="flex: 1"
              @click="router.push({ path: '/search', query: { probeId: String(lastSavedId) } })"
            >
              <template #icon><Search :size="14" :stroke-width="1.6" /></template>
            </Button>
            <Button
              size="small"
              severity="secondary"
              outlined
              label="Comparar 1:1"
              style="flex: 1"
              @click="
                router.push({
                  path: '/compare',
                  query: { probeId: String(lastSavedId), candidateId: String(selectedSampleId) }
                })
              "
            >
              <template #icon><GitCompareArrows :size="14" :stroke-width="1.6" /></template>
            </Button>
          </div>
        </div>
      </aside>

      <!-- Right Live Preview & Sweep Stage -->
      <div class="stack-20">
        <!-- Scorecard -->
        <section class="lab-panel">
          <div class="row-between">
            <div class="row-12">
              <div>
                <div style="font-size: 12px; color: var(--lab-text-muted)">Score contra original</div>
                <div class="row-8">
                  <span class="mono" style="font-size: 28px; font-weight: 600">
                    {{ preview ? preview.matchAgainstOriginal.score.toFixed(2) : '—' }}
                  </span>
                  <span
                    v-if="preview"
                    class="lab-pill"
                    :class="preview.matchAgainstOriginal.matched ? 'lab-pill-success' : 'lab-pill-danger'"
                  >
                    {{ preview.matchAgainstOriginal.matched ? 'Coincide' : 'No coincide' }}
                  </span>
                </div>
              </div>

              <div v-if="preview" class="score-meta-divider mono">
                <div>
                  Minucias: <strong>{{ preview.originalMetrics.minutiaCount }}</strong> →
                  <strong>{{ preview.augmentedMetrics.minutiaCount }}</strong>
                </div>
                <div>
                  Pares AFIS: <strong>{{ preview.matchAgainstOriginal.matchedMinutiaeCount }}</strong> ·
                  {{ preview.matchAgainstOriginal.durationMs }} ms
                </div>
                <div style="color: var(--lab-accent)">{{ preview.summary }}</div>
              </div>
            </div>

            <div class="row-8">
              <Button
                size="small"
                :severity="viewMode === 'split' ? 'primary' : 'secondary'"
                :outlined="viewMode !== 'split'"
                label="Lado a lado"
                @click="viewMode = 'split'"
              />
              <Button
                size="small"
                :severity="viewMode === 'pairing' ? 'primary' : 'secondary'"
                :outlined="viewMode !== 'pairing'"
                label="Grafo de cruce"
                @click="viewMode = 'pairing'"
              />
            </div>
          </div>
        </section>

        <!-- Dual Visual Stage -->
        <section v-if="preview">
          <div v-if="viewMode === 'split'" class="grid-2">
            <FingerprintCanvas
              :imageSrc="preview.originalImageDataUrl"
              :imageWidth="preview.originalMetrics.imageWidth"
              :imageHeight="preview.originalMetrics.imageHeight"
              :templateWidth="preview.originalMetrics.templateWidth"
              :templateHeight="preview.originalMetrics.templateHeight"
              :dpi="preview.originalMetrics.dpi"
              :minutiae="preview.originalMetrics.minutiae"
              :matchedIndices="preview.matchAgainstOriginal.pairs.map((p) => p.probeIndex)"
              :rootIndex="preview.matchAgainstOriginal.rootPair?.probeIndex ?? null"
              label="Original"
              :maxHeight="380"
            />
            <FingerprintCanvas
              :imageSrc="preview.augmentedImageDataUrl"
              :imageWidth="preview.augmentedMetrics.imageWidth"
              :imageHeight="preview.augmentedMetrics.imageHeight"
              :templateWidth="preview.augmentedMetrics.templateWidth"
              :templateHeight="preview.augmentedMetrics.templateHeight"
              :dpi="preview.augmentedMetrics.dpi"
              :minutiae="preview.augmentedMetrics.minutiae"
              :matchedIndices="preview.matchAgainstOriginal.pairs.map((p) => p.candidateIndex)"
              :rootIndex="preview.matchAgainstOriginal.rootPair?.candidateIndex ?? null"
              :label="loadingPreview ? 'Procesando...' : `Aumentada (${preview.summary})`"
              :maxHeight="380"
            />
          </div>

          <MatchPairingStage
            v-else-if="pairingProbe && pairingAugmented"
            :probe="pairingProbe"
            :candidate="pairingAugmented"
            :match="preview.matchAgainstOriginal"
          />
        </section>

        <!-- Automated Augmentation Stress Sweep -->
        <section class="lab-panel stack-16">
          <div class="row-between">
            <div>
              <h2 class="lab-panel-title">Barrido automático de robustez (Stress Sweep)</h2>
              <p class="lab-panel-subtitle">
                Ejecuta los 17 presets (rotaciones 15°..270°, espejos, negativo, desenfoque, ruido, seco/húmedo, oclusión) sobre la muestra actual
              </p>
            </div>
            <div class="row-12">
              <label class="row-8" style="font-size: 12px; color: var(--lab-text-secondary); cursor: pointer">
                <ToggleSwitch v-model="saveSweepVariants" />
                <span>Guardar las 17 variantes en SQLite</span>
              </label>
              <Button
                size="small"
                label="Ejecutar barrido"
                :loading="runningSweep"
                :disabled="!selectedSampleId"
                @click="runStressSweep"
              >
                <template #icon><FlaskConical :size="14" :stroke-width="1.6" /></template>
              </Button>
            </div>
          </div>

          <template v-if="sweepResult">
            <div class="row-12 mono" style="font-size: 13px">
              <span class="lab-pill lab-pill-accent">
                Tasa de acierto: {{ sweepResult.passRatePct.toFixed(1) }}% ({{ sweepResult.passedCount }}/{{ sweepResult.totalPresets }})
              </span>
              <span class="lab-pill lab-pill-neutral">Score medio: {{ sweepResult.averageScore.toFixed(1) }}</span>
              <span class="lab-pill lab-pill-neutral">Duración: {{ sweepResult.totalDurationMs }} ms</span>
            </div>

            <ScoreCharts
              mode="sweep"
              :sweepItems="sweepResult.items"
              :threshold="sweepResult.threshold"
            />

            <DataTable :value="sweepResult.items" size="small" stripedRows>
              <Column header="Vista" style="width: 64px">
                <template #body="{ data }">
                  <img
                    :src="data.thumbnailDataUrl"
                    :alt="data.presetName"
                    style="width: 40px; height: 40px; object-fit: contain; background: #0d1117; border-radius: 4px"
                  />
                </template>
              </Column>
              <Column field="presetName" header="Transformación">
                <template #body="{ data }">
                  <div style="font-weight: 500">{{ data.presetName }}</div>
                  <div class="mono" style="font-size: 11px; color: var(--lab-text-muted)">{{ data.summary }}</div>
                </template>
              </Column>
              <Column field="category" header="Categoría" style="width: 110px" />
              <Column field="score" header="Score" style="width: 90px">
                <template #body="{ data }">
                  <span class="mono" style="font-weight: 600">{{ data.score.toFixed(1) }}</span>
                </template>
              </Column>
              <Column header="Minucias" style="width: 120px">
                <template #body="{ data }">
                  <span class="mono">{{ data.minutiaCount }} ({{ data.minutiaeRetentionPct }}%)</span>
                </template>
              </Column>
              <Column field="matchedMinutiaeCount" header="Pares" style="width: 80px">
                <template #body="{ data }">
                  <span class="mono">{{ data.matchedMinutiaeCount }}</span>
                </template>
              </Column>
              <Column header="Resultado" style="width: 110px">
                <template #body="{ data }">
                  <span class="lab-pill" :class="data.matched ? 'lab-pill-success' : 'lab-pill-danger'">
                    {{ data.matched ? 'Match' : 'Fallo' }}
                  </span>
                </template>
              </Column>
            </DataTable>
          </template>
        </section>
      </div>
    </div>
  </div>
</template>

<style scoped>
.ctrl-label {
  display: block;
  font-size: 12px;
  font-weight: 500;
  color: var(--lab-text-secondary);
  margin-bottom: 6px;
}

.ctrl-section {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding-top: 12px;
  border-top: 1px solid var(--lab-border);
}

.ctrl-heading {
  font-size: 12px;
  font-weight: 600;
  color: var(--lab-text);
}

.ctrl-name {
  font-size: 12px;
  color: var(--lab-text-secondary);
}

.ctrl-val {
  font-size: 12px;
  color: var(--lab-text);
  font-weight: 500;
}

.slider-row {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.preset-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.preset-btn {
  padding: 4px 8px;
  border-radius: 6px;
  border: 1px solid var(--lab-border-strong);
  background: var(--lab-surface-subtle);
  color: var(--lab-text);
  font-size: 11px;
  cursor: pointer;
  transition: border-color 120ms ease, background-color 120ms ease;
}

.preset-btn:hover {
  border-color: var(--lab-accent);
  color: var(--lab-accent);
}

.mini-deg {
  padding: 2px 6px;
  font-size: 11px;
  font-family: var(--lab-font-mono);
  border-radius: 5px;
  border: 1px solid var(--lab-border);
  background: var(--lab-surface-subtle);
  color: var(--lab-text-secondary);
  cursor: pointer;
}

.mini-deg.active {
  border-color: var(--lab-accent);
  background: var(--lab-accent-soft);
  color: var(--lab-accent);
}

.toggle-grid {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.toggle-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: var(--lab-text-secondary);
  cursor: pointer;
}

.score-meta-divider {
  padding-left: 16px;
  border-left: 1px solid var(--lab-border);
  font-size: 12px;
  color: var(--lab-text-secondary);
  display: flex;
  flex-direction: column;
  gap: 2px;
}
</style>
