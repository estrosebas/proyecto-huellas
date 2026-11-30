<script setup lang="ts">
import { computed, inject, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useToast } from 'primevue/usetoast'
import Button from 'primevue/button'
import Select from 'primevue/select'
import Slider from 'primevue/slider'
import ToggleSwitch from 'primevue/toggleswitch'
import InputNumber from 'primevue/inputnumber'
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import Drawer from 'primevue/drawer'
import Tabs from 'primevue/tabs'
import TabList from 'primevue/tablist'
import Tab from 'primevue/tab'
import TabPanels from 'primevue/tabpanels'
import TabPanel from 'primevue/tabpanel'
import { Eye, FlaskConical, GitCompareArrows, Trash2 } from 'lucide-vue-next'
import ScoreCharts from '@/components/ScoreCharts.vue'
import { labApi } from '@/api/labApi'
import type {
  DatasetBenchmarkResponse,
  DatasetDto,
  ExperimentDetailDto,
  ExperimentSummaryDto
} from '@/types/lab'

const router = useRouter()
const toast = useToast()
const refreshOverview = inject<() => Promise<void>>('refreshOverview')

const activeTab = ref('benchmark')
const datasets = ref<DatasetDto[]>([])
const experiments = ref<ExperimentSummaryDto[]>([])

const selectedDatasetId = ref<number | null>(null)
const includeAugmented = ref<boolean>(false)
const threshold = ref<number>(40)
const maxImpostorPairs = ref<number>(400)
const runningBenchmark = ref(false)
const benchmark = ref<DatasetBenchmarkResponse | null>(null)

const detailDrawerOpen = ref(false)
const experimentDetail = ref<ExperimentDetailDto | null>(null)

const datasetOptions = computed(() =>
  datasets.value.map((d) => ({
    label: `${d.name} (${d.originalCount} orig · ${d.augmentedCount} aug)`,
    value: d.id
  }))
)

async function loadData() {
  const [ds, exps] = await Promise.all([labApi.listDatasets(), labApi.listExperiments()])
  datasets.value = ds
  experiments.value = exps
  if (!selectedDatasetId.value && ds.length > 0) {
    selectedDatasetId.value = ds[0].id
  }
}

async function runBenchmark() {
  if (!selectedDatasetId.value) return
  runningBenchmark.value = true
  try {
    benchmark.value = await labApi.runDatasetBenchmark({
      datasetId: selectedDatasetId.value,
      includeAugmented: includeAugmented.value,
      threshold: threshold.value,
      maxImpostorPairs: maxImpostorPairs.value
    })
    toast.add({
      severity: 'success',
      summary: 'Benchmark completado',
      detail: `FAR ${benchmark.value.farPct}% · FRR ${benchmark.value.frrPct}% · EER ${benchmark.value.eerPct}%`,
      life: 4500
    })
    await Promise.all([loadData(), refreshOverview?.()])
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Error en benchmark', detail: String((err as Error).message), life: 4500 })
  } finally {
    runningBenchmark.value = false
  }
}

async function inspectExperiment(id: number) {
  try {
    experimentDetail.value = await labApi.getExperiment(id)
    detailDrawerOpen.value = true
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Error', detail: String((err as Error).message), life: 4000 })
  }
}

async function removeExperiment(id: number) {
  try {
    await labApi.deleteExperiment(id)
    if (experimentDetail.value?.summary.id === id) {
      detailDrawerOpen.value = false
      experimentDetail.value = null
    }
    await Promise.all([loadData(), refreshOverview?.()])
    toast.add({ severity: 'info', summary: 'Experimento eliminado', life: 2500 })
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Error', detail: String((err as Error).message), life: 4000 })
  }
}

onMounted(loadData)
</script>

<template>
  <div class="stack-20">
    <Tabs v-model:value="activeTab">
      <TabList>
        <Tab value="benchmark">Benchmark biométrico (FAR / FRR / EER)</Tab>
        <Tab value="history">Historial en SQLite ({{ experiments.length }})</Tab>
      </TabList>

      <TabPanels style="padding: 16px 0 0; background: transparent">
        <!-- BENCHMARK TAB -->
        <TabPanel value="benchmark">
          <div class="stack-20">
            <section class="lab-panel stack-16">
              <div>
                <h2 class="lab-panel-title">Evaluación de pares genuinos vs impostores</h2>
                <p class="lab-panel-subtitle">
                  Cruza todas las impresiones del mismo sujeto frente a distintos sujetos del dataset para medir separación de scores y curva FAR/FRR
                </p>
              </div>

              <div class="row-between" style="gap: 16px">
                <div class="row-12" style="gap: 18px">
                  <Select
                    v-model="selectedDatasetId"
                    :options="datasetOptions"
                    optionLabel="label"
                    optionValue="value"
                    size="small"
                    style="width: 290px"
                    placeholder="Selecciona un dataset"
                  />

                  <div style="width: 170px">
                    <div class="row-between" style="font-size: 12px; margin-bottom: 4px">
                      <span style="color: var(--lab-text-secondary)">Umbral</span>
                      <span class="mono">{{ threshold }}</span>
                    </div>
                    <Slider v-model="threshold" :min="0" :max="100" :step="1" />
                  </div>

                  <div style="width: 132px; flex-shrink: 0">
                    <div style="font-size: 11px; color: var(--lab-text-secondary); margin-bottom: 4px">Máx. impostores</div>
                    <InputNumber v-model="maxImpostorPairs" :min="20" :max="2000" size="small" />
                  </div>

                  <label class="row-8" style="font-size: 12px; color: var(--lab-text-secondary); cursor: pointer">
                    <ToggleSwitch v-model="includeAugmented" />
                    <span>Incluir aumentadas</span>
                  </label>
                </div>

                <Button
                  label="Ejecutar benchmark"
                  :disabled="!selectedDatasetId"
                  :loading="runningBenchmark"
                  @click="runBenchmark"
                >
                  <template #icon><FlaskConical :size="15" :stroke-width="1.6" /></template>
                </Button>
              </div>
            </section>

            <template v-if="benchmark">
              <section class="lab-stat-grid">
                <div class="lab-stat-card">
                  <div class="lab-stat-label">Media Genuinos</div>
                  <div class="lab-stat-value">{{ benchmark.genuineMean.toFixed(1) }}</div>
                  <div class="lab-stat-delta">
                    {{ benchmark.genuinePairCount }} pares (min {{ benchmark.genuineMin.toFixed(1) }} · max {{ benchmark.genuineMax.toFixed(1) }})
                  </div>
                </div>

                <div class="lab-stat-card">
                  <div class="lab-stat-label">Media Impostores</div>
                  <div class="lab-stat-value">{{ benchmark.impostorMean.toFixed(1) }}</div>
                  <div class="lab-stat-delta">
                    {{ benchmark.impostorPairCount }} pares (max {{ benchmark.impostorMax.toFixed(1) }})
                  </div>
                </div>

                <div class="lab-stat-card">
                  <div class="lab-stat-label">FAR / FRR @ {{ benchmark.threshold }}</div>
                  <div class="lab-stat-value">{{ benchmark.farPct.toFixed(1) }}% / {{ benchmark.frrPct.toFixed(1) }}%</div>
                  <div class="lab-stat-delta">
                    Exactitud {{ benchmark.accuracyPct.toFixed(1) }}% · TAR {{ benchmark.tarPct.toFixed(1) }}%
                  </div>
                </div>

                <div class="lab-stat-card">
                  <div class="lab-stat-label">EER estimado</div>
                  <div class="lab-stat-value">{{ benchmark.eerPct.toFixed(2) }}%</div>
                  <div class="lab-stat-delta">
                    Umbral EER {{ benchmark.eerThreshold }} · {{ benchmark.durationMs }} ms
                  </div>
                </div>
              </section>

              <div class="grid-2">
                <section class="lab-panel">
                  <div class="lab-panel-header">
                    <div>
                      <h3 class="lab-panel-title">Distribución de scores</h3>
                      <p class="lab-panel-subtitle">Separación entre pares genuinos e impostores</p>
                    </div>
                  </div>
                  <ScoreCharts mode="histogram" :histogram="benchmark.histogram" />
                </section>

                <section class="lab-panel">
                  <div class="lab-panel-header">
                    <div>
                      <h3 class="lab-panel-title">Curva FAR vs FRR por umbral</h3>
                      <p class="lab-panel-subtitle">Punto de equilibrio EER y línea de umbral actual</p>
                    </div>
                  </div>
                  <ScoreCharts
                    mode="curve"
                    :curve="benchmark.thresholdCurve"
                    :threshold="benchmark.threshold"
                    :eerThreshold="benchmark.eerThreshold"
                    :eerPct="benchmark.eerPct"
                  />
                </section>
              </div>

              <section class="lab-panel">
                <div class="lab-panel-header">
                  <div>
                    <h3 class="lab-panel-title">Pares destacados (falsos rechazos, falsos positivos y extremos)</h3>
                    <p class="lab-panel-subtitle">Haz clic en Inspeccionar 1:1 para ver el grafo de minucias de cualquier caso difícil</p>
                  </div>
                </div>

                <DataTable :value="benchmark.notablePairs" size="small" stripedRows>
                  <Column field="probeLabel" header="Sonda" />
                  <Column field="candidateLabel" header="Candidata" />
                  <Column header="Clase" style="width: 115px">
                    <template #body="{ data }">
                      <span class="lab-pill" :class="data.sameSubject ? 'lab-pill-accent' : 'lab-pill-neutral'">
                        {{ data.sameSubject ? 'Genuino' : 'Impostor' }}
                      </span>
                    </template>
                  </Column>
                  <Column field="score" header="Score" style="width: 95px">
                    <template #body="{ data }">
                      <span class="mono" style="font-weight: 600">{{ data.score.toFixed(2) }}</span>
                    </template>
                  </Column>
                  <Column header="Decisión" style="width: 120px">
                    <template #body="{ data }">
                      <span
                        class="lab-pill"
                        :class="
                          data.sameSubject === data.matched
                            ? 'lab-pill-success'
                            : 'lab-pill-danger'
                        "
                      >
                        {{
                          data.sameSubject && !data.matched
                            ? 'Falso rechazo'
                            : !data.sameSubject && data.matched
                              ? 'Falso positivo'
                              : data.matched
                                ? 'Acierto +'
                                : 'Rechazo ok'
                        }}
                      </span>
                    </template>
                  </Column>
                  <Column header="" style="width: 120px; text-align: right">
                    <template #body="{ data }">
                      <Button
                        size="small"
                        text
                        label="Cruce 1:1"
                        @click="
                          router.push({
                            path: '/compare',
                            query: { probeId: String(data.probeSampleId), candidateId: String(data.candidateSampleId) }
                          })
                        "
                      >
                        <template #icon><GitCompareArrows :size="13" :stroke-width="1.6" /></template>
                      </Button>
                    </template>
                  </Column>
                </DataTable>
              </section>
            </template>
          </div>
        </TabPanel>

        <!-- HISTORY TAB -->
        <TabPanel value="history">
          <section class="lab-panel">
            <DataTable
              :value="experiments"
              size="small"
              stripedRows
              emptyMessage="Todavía no hay experimentos guardados en SQLite"
            >
              <Column field="id" header="ID" style="width: 64px">
                <template #body="{ data }"><span class="mono">#{{ data.id }}</span></template>
              </Column>
              <Column field="experimentType" header="Tipo" style="width: 145px">
                <template #body="{ data }">
                  <span class="lab-pill lab-pill-neutral">{{ data.experimentType }}</span>
                </template>
              </Column>
              <Column field="name" header="Nombre" />
              <Column header="Aciertos" style="width: 110px">
                <template #body="{ data }">
                  <span class="mono">{{ data.matchedCount }} / {{ data.totalComparisons }}</span>
                </template>
              </Column>
              <Column field="bestScore" header="Mejor score" style="width: 110px">
                <template #body="{ data }">
                  <span class="mono">{{ data.bestScore.toFixed(1) }}</span>
                </template>
              </Column>
              <Column field="durationMs" header="Duración" style="width: 95px">
                <template #body="{ data }">
                  <span class="mono">{{ data.durationMs }} ms</span>
                </template>
              </Column>
              <Column header="" style="width: 140px; text-align: right">
                <template #body="{ data }">
                  <div class="row-8" style="justify-content: flex-end">
                    <Button size="small" text @click="inspectExperiment(data.id)" v-tooltip.top="'Ver detalle'">
                      <template #icon><Eye :size="14" :stroke-width="1.6" /></template>
                    </Button>
                    <Button size="small" severity="danger" text @click="removeExperiment(data.id)" v-tooltip.top="'Eliminar'">
                      <template #icon><Trash2 :size="14" :stroke-width="1.6" /></template>
                    </Button>
                  </div>
                </template>
              </Column>
            </DataTable>
          </section>
        </TabPanel>
      </TabPanels>
    </Tabs>

    <!-- Experiment Detail Drawer -->
    <Drawer
      v-model:visible="detailDrawerOpen"
      position="right"
      :style="{ width: 'min(640px, 96vw)' }"
      :header="experimentDetail ? experimentDetail.summary.name : 'Detalle de experimento'"
    >
      <div v-if="experimentDetail" class="stack-16">
        <div class="row-8 mono">
          <span class="lab-pill lab-pill-accent">{{ experimentDetail.summary.experimentType }}</span>
          <span class="lab-pill lab-pill-neutral">Umbral {{ experimentDetail.summary.threshold }}</span>
          <span class="lab-pill lab-pill-neutral">{{ experimentDetail.summary.durationMs }} ms</span>
        </div>

        <DataTable :value="experimentDetail.items" size="small" stripedRows>
          <Column field="probeLabel" header="Sonda" />
          <Column field="candidateLabel" header="Candidata / Transform" />
          <Column field="score" header="Score" style="width: 85px">
            <template #body="{ data }">
              <span class="mono" style="font-weight: 600">{{ data.score.toFixed(1) }}</span>
            </template>
          </Column>
          <Column header="Match" style="width: 85px">
            <template #body="{ data }">
              <span class="lab-pill" :class="data.matched ? 'lab-pill-success' : 'lab-pill-danger'">
                {{ data.matched ? 'Sí' : 'No' }}
              </span>
            </template>
          </Column>
        </DataTable>
      </div>
    </Drawer>
  </div>
</template>
