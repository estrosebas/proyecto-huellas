<script setup lang="ts">
import { computed, inject, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useToast } from 'primevue/usetoast'
import Button from 'primevue/button'
import Select from 'primevue/select'
import Slider from 'primevue/slider'
import ToggleSwitch from 'primevue/toggleswitch'
import InputNumber from 'primevue/inputnumber'
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import Tabs from 'primevue/tabs'
import TabList from 'primevue/tablist'
import Tab from 'primevue/tab'
import TabPanels from 'primevue/tabpanels'
import TabPanel from 'primevue/tabpanel'
import { GitCompareArrows, Search, Upload } from 'lucide-vue-next'
import { fileToBase64, labApi } from '@/api/labApi'
import {
  defaultAugmentationConfig,
  type AugmentationConfig,
  type DatasetDto,
  type IdentifyResponse,
  type SampleSummaryDto
} from '@/types/lab'

const route = useRoute()
const router = useRouter()
const toast = useToast()
const refreshOverview = inject<() => Promise<void>>('refreshOverview')

const activeTab = ref('identify')
const samples = ref<SampleSummaryDto[]>([])
const datasets = ref<DatasetDto[]>([])

const probeSampleId = ref<number | null>(route.query.probeId ? Number(route.query.probeId) : null)
const probeUploadBase64 = ref<string | null>(null)
const probeUploadName = ref<string | null>(null)
const targetDatasetId = ref<number>(0)
const includeAugmented = ref<boolean>(true)
const excludeSelf = ref<boolean>(true)
const threshold = ref<number>(40)
const topK = ref<number>(15)
const applyProbeAug = ref<boolean>(false)
const probeAug = ref<AugmentationConfig>(defaultAugmentationConfig())

const searching = ref(false)
const result = ref<IdentifyResponse | null>(null)

// Legacy /api/huella/buscar console
const legacySampleId = ref<number | null>(null)
const legacyUploadBase64 = ref<string | null>(null)
const legacyUploadName = ref<string | null>(null)
const legacyLoading = ref(false)
const legacyStatus = ref<string | null>(null)
const legacyResponseJson = ref<string | null>(null)

const sampleOptions = computed(() =>
  samples.value.map((s) => ({
    label: `#${s.id} · ${s.label} (${s.datasetCode}${s.augmented ? ' · AUG' : ''})`,
    value: s.id
  }))
)

const datasetOptions = computed(() => [
  { label: 'Toda la base SQLite', value: 0 },
  ...datasets.value.map((d) => ({ label: `${d.name} (${d.totalCount})`, value: d.id }))
])

async function onUploadProbe(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (!file) return
  probeUploadBase64.value = await fileToBase64(file)
  probeUploadName.value = file.name
  probeSampleId.value = null
}

async function onUploadLegacy(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (!file) return
  legacyUploadBase64.value = await fileToBase64(file)
  legacyUploadName.value = file.name
  legacySampleId.value = null
}

async function runSearch() {
  if (!probeSampleId.value && !probeUploadBase64.value) {
    toast.add({ severity: 'warn', summary: 'Selecciona una sonda', life: 3000 })
    return
  }
  searching.value = true
  try {
    result.value = await labApi.identifyOneToMany({
      probeSampleId: probeSampleId.value,
      probeImageBase64: probeUploadBase64.value,
      probeAugmentation: applyProbeAug.value ? probeAug.value : null,
      datasetId: targetDatasetId.value > 0 ? targetDatasetId.value : null,
      includeAugmented: includeAugmented.value,
      excludeSelf: excludeSelf.value,
      threshold: threshold.value,
      topK: topK.value,
      saveExperiment: true
    })
    await refreshOverview?.()
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Error en búsqueda 1:N', detail: String((err as Error).message), life: 4500 })
  } finally {
    searching.value = false
  }
}

async function testLegacyEndpoint() {
  legacyLoading.value = true
  legacyStatus.value = null
  legacyResponseJson.value = null
  try {
    let base64 = legacyUploadBase64.value
    if (!base64 && legacySampleId.value) {
      const resp = await fetch(`/api/lab/samples/${legacySampleId.value}/image`)
      const blob = await resp.blob()
      base64 = await fileToBase64(new File([blob], 'probe.png', { type: 'image/png' }))
    }
    if (!base64) {
      toast.add({ severity: 'warn', summary: 'Selecciona o sube una huella', life: 3000 })
      return
    }
    const resp = await fetch('/api/huella/buscar', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ fingerprint: base64 })
    })
    legacyStatus.value = `HTTP ${resp.status} ${resp.statusText}`
    const data = await resp.json()
    legacyResponseJson.value = JSON.stringify(data, null, 2)
  } catch (err) {
    legacyStatus.value = 'ERROR'
    legacyResponseJson.value = String((err as Error).message)
  } finally {
    legacyLoading.value = false
  }
}

onMounted(async () => {
  const [sampleList, dsList] = await Promise.all([labApi.listSamples(), labApi.listDatasets()])
  samples.value = sampleList
  datasets.value = dsList
  if (sampleList.length > 0) {
    const augSample = sampleList.find((s) => s.augmented)
    if (!probeSampleId.value) probeSampleId.value = augSample ? augSample.id : sampleList[0].id
    legacySampleId.value = sampleList[0].id
    await runSearch()
  }
})
</script>

<template>
  <div class="stack-20">
    <Tabs v-model:value="activeTab">
      <TabList>
        <Tab value="identify">Identificación 1:N (FingerLab SQLite)</Tab>
        <Tab value="legacy">Consola API Legacy (/api/huella/buscar)</Tab>
      </TabList>

      <TabPanels style="padding: 16px 0 0; background: transparent">
        <TabPanel value="identify">
          <div class="stack-20">
            <section class="lab-panel stack-16">
              <div class="grid-2">
                <div class="stack-12">
                  <label class="field-label">Huella Sonda (puedes elegir una variante aumentada)</label>
                  <Select
                    v-model="probeSampleId"
                    :options="sampleOptions"
                    optionLabel="label"
                    optionValue="value"
                    filter
                    size="small"
                    @update:modelValue="probeUploadBase64 = null; probeUploadName = null"
                  />
                  <label class="lab-file-btn">
                    <Upload :size="14" :stroke-width="1.6" />
                    <span>{{ probeUploadName || 'O subir imagen local (.png / .tif / .bmp)' }}</span>
                    <input type="file" accept=".png,.jpg,.jpeg,.bmp,.tif,.tiff" @change="onUploadProbe" />
                  </label>
                </div>

                <div class="stack-12">
                  <label class="field-label">Alcance de búsqueda</label>
                  <Select
                    v-model="targetDatasetId"
                    :options="datasetOptions"
                    optionLabel="label"
                    optionValue="value"
                    size="small"
                  />
                  <div class="row-12" style="padding-top: 4px">
                    <label class="row-8" style="font-size: 12px; color: var(--lab-text-secondary); cursor: pointer">
                      <ToggleSwitch v-model="includeAugmented" />
                      <span>Incluir aumentadas</span>
                    </label>
                    <label class="row-8" style="font-size: 12px; color: var(--lab-text-secondary); cursor: pointer">
                      <ToggleSwitch v-model="excludeSelf" />
                      <span>Excluir sí misma</span>
                    </label>
                  </div>
                </div>
              </div>

              <div class="row-between" style="padding-top: 12px; border-top: 1px solid var(--lab-border)">
                <div class="row-12">
                  <div style="width: 180px">
                    <div class="row-between" style="font-size: 12px; margin-bottom: 6px">
                      <span style="color: var(--lab-text-secondary)">Umbral</span>
                      <span class="mono">{{ threshold }}</span>
                    </div>
                    <Slider v-model="threshold" :min="0" :max="100" :step="1" />
                  </div>

                  <div style="width: 110px">
                    <label class="field-label" style="margin-bottom: 4px">Top-K</label>
                    <InputNumber v-model="topK" :min="1" :max="100" size="small" style="width: 100%" />
                  </div>

                  <label class="row-8" style="font-size: 12px; color: var(--lab-text-secondary); cursor: pointer">
                    <ToggleSwitch v-model="applyProbeAug" />
                    <span>Rotar/invertir sonda al vuelo</span>
                  </label>
                </div>

                <Button label="Buscar en galería 1:N" :loading="searching" @click="runSearch">
                  <template #icon><Search :size="15" :stroke-width="1.6" /></template>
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
                    <ToggleSwitch v-model="probeAug.invertTone" />
                    <span>Negativo</span>
                  </label>
                </div>
              </div>
            </section>

            <!-- Results -->
            <section v-if="result" class="lab-panel stack-16">
              <div class="row-between">
                <div class="row-12">
                  <img
                    :src="result.probe.imageUrlOrDataUrl"
                    :alt="result.probe.label"
                    style="width: 52px; height: 52px; object-fit: contain; background: #0d1117; border-radius: 6px; padding: 3px"
                  />
                  <div>
                    <div style="font-weight: 600">{{ result.probe.label }}</div>
                    <div class="mono" style="font-size: 12px; color: var(--lab-text-muted)">
                      {{ result.probe.minutiaCount }} minucias · {{ result.totalCandidatesEvaluated }} candidatas evaluadas en {{ result.durationMs }} ms ({{ result.comparisonsPerSecond }} comp/s)
                    </div>
                  </div>
                </div>
                <span
                  class="lab-pill"
                  :class="result.matchedCount > 0 ? 'lab-pill-success' : 'lab-pill-danger'"
                >
                  {{ result.matchedCount }} coincidencia(s) ≥ {{ result.threshold }}
                </span>
              </div>

              <DataTable :value="result.hits" size="small" stripedRows emptyMessage="Sin candidatas en el alcance seleccionado">
                <Column field="rank" header="#" style="width: 54px">
                  <template #body="{ data }">
                    <span class="mono">#{{ data.rank }}</span>
                  </template>
                </Column>
                <Column header="Huella" style="width: 66px">
                  <template #body="{ data }">
                    <img
                      :src="data.imageUrl"
                      :alt="data.label"
                      style="width: 40px; height: 40px; object-fit: contain; background: #0d1117; border-radius: 4px"
                    />
                  </template>
                </Column>
                <Column header="Candidata">
                  <template #body="{ data }">
                    <div class="row-8" style="gap: 6px">
                      <span style="font-weight: 500">{{ data.label }}</span>
                      <span v-if="data.augmented" class="lab-pill lab-pill-accent" style="font-size: 10px">AUG</span>
                      <span v-if="data.sameSubject" class="lab-pill lab-pill-neutral" style="font-size: 10px">Mismo sujeto</span>
                    </div>
                    <div class="mono" style="font-size: 11px; color: var(--lab-text-muted)">
                      {{ data.datasetCode }} · Sujeto {{ data.subjectCode }} · {{ data.minutiaCount }} min
                    </div>
                  </template>
                </Column>
                <Column header="Score" style="width: 190px">
                  <template #body="{ data }">
                    <div class="row-8" style="gap: 8px">
                      <div class="hit-bar-track">
                        <div
                          class="hit-bar-fill"
                          :class="data.matched ? 'pass' : 'fail'"
                          :style="{ width: `${Math.min(100, (data.score / Math.max(80, result.hits[0]?.score || 80)) * 100)}%` }"
                        />
                      </div>
                      <span class="mono" style="width: 48px; text-align: right; font-weight: 600">
                        {{ data.score.toFixed(1) }}
                      </span>
                    </div>
                  </template>
                </Column>
                <Column header="Veredicto" style="width: 105px">
                  <template #body="{ data }">
                    <span class="lab-pill" :class="data.matched ? 'lab-pill-success' : 'lab-pill-neutral'">
                      {{ data.matched ? 'Match' : 'No match' }}
                    </span>
                  </template>
                </Column>
                <Column header="" style="width: 120px; text-align: right">
                  <template #body="{ data }">
                    <Button
                      v-if="result.probe.sampleId"
                      size="small"
                      text
                      label="Cruce 1:1"
                      @click="
                        router.push({
                          path: '/compare',
                          query: { probeId: String(result.probe.sampleId), candidateId: String(data.sampleId) }
                        })
                      "
                    >
                      <template #icon><GitCompareArrows :size="13" :stroke-width="1.6" /></template>
                    </Button>
                  </template>
                </Column>
              </DataTable>
            </section>
          </div>
        </TabPanel>

        <!-- LEGACY API CONSOLE -->
        <TabPanel value="legacy">
          <div class="lab-panel stack-16" style="max-width: 720px">
            <div>
              <h2 class="lab-panel-title">Consola directa: POST /api/huella/buscar</h2>
              <p class="lab-panel-subtitle">
                Mantiene compatibilidad 100% con el endpoint original contra la tabla family_and_friends en SQLite embebido
              </p>
            </div>

            <div class="stack-12">
              <label class="field-label">Enviar muestra existente como Base64</label>
              <Select
                v-model="legacySampleId"
                :options="sampleOptions"
                optionLabel="label"
                optionValue="value"
                filter
                size="small"
                @update:modelValue="legacyUploadBase64 = null; legacyUploadName = null"
              />
              <label class="lab-file-btn">
                <Upload :size="14" :stroke-width="1.6" />
                <span>{{ legacyUploadName || 'O subir imagen de huella local' }}</span>
                <input type="file" accept=".png,.jpg,.jpeg,.bmp,.tif,.tiff" @change="onUploadLegacy" />
              </label>

              <div>
                <Button label="Invocar POST /api/huella/buscar" :loading="legacyLoading" @click="testLegacyEndpoint">
                  <template #icon><Search :size="14" :stroke-width="1.6" /></template>
                </Button>
              </div>
            </div>

            <div v-if="legacyStatus" class="stack-12">
              <span class="lab-pill lab-pill-neutral">{{ legacyStatus }}</span>
              <pre class="json-pre mono">{{ legacyResponseJson }}</pre>
            </div>
          </div>
        </TabPanel>
      </TabPanels>
    </Tabs>
  </div>
</template>

<style scoped>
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

.hit-bar-track {
  flex: 1;
  height: 8px;
  background: var(--lab-surface-subtle);
  border-radius: 4px;
  overflow: hidden;
}

.hit-bar-fill {
  height: 100%;
  border-radius: 4px;
}

.hit-bar-fill.pass {
  background: var(--lab-accent);
}

.hit-bar-fill.fail {
  background: var(--lab-text-muted);
  opacity: 0.45;
}

.json-pre {
  margin: 0;
  padding: 12px;
  border-radius: 8px;
  background: var(--lab-surface-subtle);
  border: 1px solid var(--lab-border);
  font-size: 12px;
  overflow-x: auto;
}
</style>
