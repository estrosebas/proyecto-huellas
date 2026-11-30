<script setup lang="ts">
import { inject, onMounted, ref, type Ref } from 'vue'
import { useRouter } from 'vue-router'
import Button from 'primevue/button'
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import {
  ArrowRight,
  Database,
  FlaskConical,
  GitCompareArrows,
  RefreshCw,
  Search,
  SlidersHorizontal,
  Workflow
} from 'lucide-vue-next'
import { formatBytes, labApi } from '@/api/labApi'
import type { LabOverviewDto } from '@/types/lab'

const router = useRouter()
const injectedOverview = inject<Ref<LabOverviewDto | null>>('labOverview')
const refreshShellOverview = inject<() => Promise<void>>('refreshOverview')

const overview = ref<LabOverviewDto | null>(injectedOverview?.value ?? null)
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    overview.value = await labApi.getOverview()
    await refreshShellOverview?.()
  } finally {
    loading.value = false
  }
}

function formatExpType(type: string) {
  switch (type) {
    case 'VERIFY_1_TO_1':
      return '1:1'
    case 'IDENTIFY_1_TO_N':
      return '1:N'
    case 'AUGMENTATION_SWEEP':
      return 'Sweep'
    case 'DATASET_BENCHMARK':
      return 'Benchmark'
    default:
      return type
  }
}

onMounted(load)
</script>

<template>
  <div class="stack-20">
    <!-- Stat Row -->
    <section class="lab-stat-grid">
      <div class="lab-stat-card">
        <div class="lab-stat-label">Muestras en SQLite</div>
        <div class="lab-stat-value">{{ overview?.totalSamples ?? 0 }}</div>
        <div class="lab-stat-delta">
          {{ overview?.originalSamples ?? 0 }} originales · {{ overview?.augmentedSamples ?? 0 }} aumentadas
        </div>
      </div>

      <div class="lab-stat-card">
        <div class="lab-stat-label">Datasets cargados</div>
        <div class="lab-stat-value">{{ overview?.totalDatasets ?? 0 }}</div>
        <div class="lab-stat-delta">
          {{ overview ? formatBytes(overview.databaseSizeBytes) : '0 B' }} en disco
        </div>
      </div>

      <div class="lab-stat-card">
        <div class="lab-stat-label">Minucias promedio</div>
        <div class="lab-stat-value">{{ overview ? overview.averageMinutiaCount.toFixed(1) : '0.0' }}</div>
        <div class="lab-stat-delta">
          {{ overview ? formatBytes(overview.totalTemplateMemoryBytes) : '0 B' }} templates en RAM
        </div>
      </div>

      <div class="lab-stat-card">
        <div class="lab-stat-label">Experimentos registrados</div>
        <div class="lab-stat-value">{{ overview?.totalExperiments ?? 0 }}</div>
        <div class="lab-stat-delta">
          Umbral base {{ overview?.defaultThreshold ?? 40 }} · {{ overview?.defaultDpi ?? 500 }} DPI
        </div>
      </div>
    </section>

    <!-- Main Asymmetric Grid -->
    <div class="grid-wide-narrow">
      <div class="stack-20">
        <!-- Installed Datasets -->
        <section class="lab-panel">
          <div class="lab-panel-header">
            <div>
              <h2 class="lab-panel-title">Datasets locales</h2>
              <p class="lab-panel-subtitle">Huellas normalizadas y templates CBOR extraídos en SQLite</p>
            </div>
            <div class="row-8">
              <Button size="small" severity="secondary" outlined @click="load" :loading="loading">
                <template #icon><RefreshCw :size="14" :stroke-width="1.6" /></template>
              </Button>
              <Button size="small" label="Explorar catálogo" @click="router.push('/datasets')">
                <template #icon><Database :size="14" :stroke-width="1.6" /></template>
              </Button>
            </div>
          </div>

          <DataTable
            :value="overview?.datasets || []"
            size="small"
            stripedRows
            responsiveLayout="scroll"
            emptyMessage="Aún no hay datasets cargados"
          >
            <Column field="name" header="Dataset">
              <template #body="{ data }">
                <div style="font-weight: 500">{{ data.name }}</div>
                <div class="mono" style="font-size: 11px; color: var(--lab-text-muted)">
                  {{ data.code }} · {{ data.sensorType || data.sourceType }}
                </div>
              </template>
            </Column>
            <Column field="defaultDpi" header="DPI" style="width: 78px">
              <template #body="{ data }">
                <span class="mono">{{ data.defaultDpi }}</span>
              </template>
            </Column>
            <Column header="Muestras" style="width: 140px">
              <template #body="{ data }">
                <span class="mono">{{ data.originalCount }}</span>
                <span
                  v-if="data.augmentedCount > 0"
                  class="mono"
                  style="color: var(--lab-accent); margin-left: 6px; font-size: 12px"
                >
                  +{{ data.augmentedCount }} aug
                </span>
              </template>
            </Column>
            <Column header="" style="width: 110px; text-align: right">
              <template #body="{ data }">
                <Button
                  size="small"
                  text
                  label="Abrir"
                  @click="router.push({ path: '/datasets', query: { datasetId: String(data.id), tab: 'gallery' } })"
                />
              </template>
            </Column>
          </DataTable>
        </section>

        <!-- Recent Experiments -->
        <section class="lab-panel">
          <div class="lab-panel-header">
            <div>
              <h2 class="lab-panel-title">Actividad reciente</h2>
              <p class="lab-panel-subtitle">Últimas comparaciones 1:1, búsquedas 1:N, barridos y benchmarks</p>
            </div>
            <Button size="small" severity="secondary" text label="Ver todo" @click="router.push('/experiments')" />
          </div>

          <DataTable
            :value="overview?.recentExperiments || []"
            size="small"
            stripedRows
            emptyMessage="Todavía no has ejecutado experimentos en esta sesión"
          >
            <Column field="experimentType" header="Tipo" style="width: 100px">
              <template #body="{ data }">
                <span class="lab-pill lab-pill-neutral">{{ formatExpType(data.experimentType) }}</span>
              </template>
            </Column>
            <Column field="name" header="Experimento">
              <template #body="{ data }">
                <span style="font-weight: 500">{{ data.name }}</span>
              </template>
            </Column>
            <Column field="bestScore" header="Mejor score" style="width: 110px">
              <template #body="{ data }">
                <span class="mono">{{ data.bestScore.toFixed(1) }}</span>
              </template>
            </Column>
            <Column header="Aciertos" style="width: 110px">
              <template #body="{ data }">
                <span class="mono">{{ data.matchedCount }} / {{ data.totalComparisons }}</span>
              </template>
            </Column>
            <Column field="durationMs" header="Tiempo" style="width: 90px">
              <template #body="{ data }">
                <span class="mono">{{ data.durationMs }} ms</span>
              </template>
            </Column>
          </DataTable>
        </section>
      </div>

      <!-- Right Narrow Column: Workflows & Runtime Info -->
      <div class="stack-20">
        <section class="lab-panel">
          <div class="lab-panel-header">
            <div>
              <h2 class="lab-panel-title">Flujos del laboratorio</h2>
              <p class="lab-panel-subtitle">Acciones directas sobre el motor SourceAFIS</p>
            </div>
          </div>

          <div class="stack-12">
            <button type="button" class="action-tile" @click="router.push('/datasets')">
              <div class="action-tile-icon"><Database :size="16" :stroke-width="1.6" /></div>
              <div class="action-tile-body">
                <div class="action-tile-title">Descargar dataset FVC gratuito</div>
                <div class="action-tile-desc">Importa FVC2000/2002/2004 (80 huellas c/u) o sube un ZIP</div>
              </div>
              <ArrowRight :size="15" :stroke-width="1.6" class="action-arrow" />
            </button>

            <button type="button" class="action-tile" @click="router.push('/augment')">
              <div class="action-tile-icon"><SlidersHorizontal :size="16" :stroke-width="1.6" /></div>
              <div class="action-tile-body">
                <div class="action-tile-title">Laboratorio de augmentación</div>
                <div class="action-tile-desc">Rota, refleja en espejo, invierte tonos y guarda variantes</div>
              </div>
              <ArrowRight :size="15" :stroke-width="1.6" class="action-arrow" />
            </button>

            <button type="button" class="action-tile" @click="router.push('/compare')">
              <div class="action-tile-icon"><GitCompareArrows :size="16" :stroke-width="1.6" /></div>
              <div class="action-tile-body">
                <div class="action-tile-title">Comparador 1:1 con grafo AFIS</div>
                <div class="action-tile-desc">Visualiza pares de minucias y desglose exacto del score</div>
              </div>
              <ArrowRight :size="15" :stroke-width="1.6" class="action-arrow" />
            </button>

            <button type="button" class="action-tile" @click="router.push('/search')">
              <div class="action-tile-icon"><Search :size="16" :stroke-width="1.6" /></div>
              <div class="action-tile-body">
                <div class="action-tile-title">Identificación 1:N y API legacy</div>
                <div class="action-tile-desc">Busca huellas aumentadas contra toda la base SQLite</div>
              </div>
              <ArrowRight :size="15" :stroke-width="1.6" class="action-arrow" />
            </button>

            <button type="button" class="action-tile" @click="router.push('/experiments')">
              <div class="action-tile-icon"><FlaskConical :size="16" :stroke-width="1.6" /></div>
              <div class="action-tile-body">
                <div class="action-tile-title">Benchmark FAR / FRR / EER</div>
                <div class="action-tile-desc">Evalúa genuinos vs impostores en cualquier dataset</div>
              </div>
              <ArrowRight :size="15" :stroke-width="1.6" class="action-arrow" />
            </button>

            <button type="button" class="action-tile" @click="router.push('/cicd')">
              <div class="action-tile-icon"><Workflow :size="16" :stroke-width="1.6" /></div>
              <div class="action-tile-body">
                <div class="action-tile-title">Simulador CI/CD (Mock)</div>
                <div class="action-tile-desc">Prueba builds exitosos, Quality Gates y Release CD en vivo</div>
              </div>
              <ArrowRight :size="15" :stroke-width="1.6" class="action-arrow" />
            </button>
          </div>
        </section>

        <section class="lab-panel">
          <div class="lab-panel-header">
            <h2 class="lab-panel-title">Entorno embebido</h2>
          </div>
          <div class="stack-12" style="font-size: 13px">
            <div class="row-between">
              <span style="color: var(--lab-text-secondary)">Motor biométrico</span>
              <span class="mono">SourceAFIS {{ overview?.sourceAfisVersion ?? '3.18.1' }}</span>
            </div>
            <div class="row-between">
              <span style="color: var(--lab-text-secondary)">Base de datos</span>
              <span class="mono">{{ overview?.databaseEngine ?? 'SQLite' }}</span>
            </div>
            <div class="row-between">
              <span style="color: var(--lab-text-secondary)">Archivo SQLite</span>
              <span class="mono" style="font-size: 12px">{{ overview?.databasePath ?? './data/fingerlab.db' }}</span>
            </div>
            <div class="row-between">
              <span style="color: var(--lab-text-secondary)">Empaquetado</span>
              <span class="mono">Spring Boot Fat JAR</span>
            </div>
          </div>
        </section>
      </div>
    </div>
  </div>
</template>

<style scoped>
.action-tile {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  text-align: left;
  padding: 12px;
  background-color: var(--lab-surface-subtle);
  border: 1px solid var(--lab-border);
  border-radius: var(--lab-radius-control);
  cursor: pointer;
  color: var(--lab-text);
  font-family: var(--lab-font-sans);
  transition: border-color 140ms ease, background-color 140ms ease;
}

.action-tile:hover {
  border-color: var(--lab-accent);
  background-color: var(--lab-surface);
}

.action-tile-icon {
  width: 32px;
  height: 32px;
  border-radius: 7px;
  background-color: var(--lab-surface);
  border: 1px solid var(--lab-border);
  display: grid;
  place-items: center;
  color: var(--lab-accent);
  flex-shrink: 0;
}

.action-tile-body {
  flex: 1;
  min-width: 0;
}

.action-tile-title {
  font-size: 13px;
  font-weight: 500;
  color: var(--lab-text);
}

.action-tile-desc {
  font-size: 12px;
  color: var(--lab-text-secondary);
}

.action-arrow {
  color: var(--lab-text-muted);
  flex-shrink: 0;
}
</style>
