<script setup lang="ts">
import { computed, inject, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useToast } from 'primevue/usetoast'
import Button from 'primevue/button'
import Select from 'primevue/select'
import InputText from 'primevue/inputtext'
import InputNumber from 'primevue/inputnumber'
import Drawer from 'primevue/drawer'
import Tabs from 'primevue/tabs'
import TabList from 'primevue/tablist'
import Tab from 'primevue/tab'
import TabPanels from 'primevue/tabpanels'
import TabPanel from 'primevue/tabpanel'
import {
  Download,
  GitCompareArrows,
  Layers,
  RefreshCw,
  Search,
  SlidersHorizontal,
  Trash2,
  Upload
} from 'lucide-vue-next'
import FingerprintCanvas from '@/components/FingerprintCanvas.vue'
import { formatBytes, labApi } from '@/api/labApi'
import type {
  CatalogDatasetItem,
  DatasetDto,
  SampleDetailDto,
  SampleSummaryDto
} from '@/types/lab'

const route = useRoute()
const router = useRouter()
const toast = useToast()
const refreshOverview = inject<() => Promise<void>>('refreshOverview')

const activeTab = ref<string>(route.query.tab === 'gallery' ? 'gallery' : 'catalog')
const catalog = ref<CatalogDatasetItem[]>([])
const datasets = ref<DatasetDto[]>([])
const samples = ref<SampleSummaryDto[]>([])
const subjects = ref<string[]>([])

const loadingCatalog = ref(false)
const importingCode = ref<string | null>(null)
const importMaxSamples = ref<number>(40)
const loadingSamples = ref(false)

// Filters
const selectedDatasetId = ref<number>(
  route.query.datasetId ? Number(route.query.datasetId) : 0
)
const filterAugmented = ref<string>('all')
const selectedSubject = ref<string>('ALL')
const searchQuery = ref('')

// Inspector Drawer
const drawerOpen = ref(false)
const inspectedSample = ref<SampleDetailDto | null>(null)
const loadingInspector = ref(false)
const diagnosticLayers = ref<Record<string, string> | null>(null)
const loadingLayers = ref(false)
const reextractDpi = ref<number>(500)
const reextracting = ref(false)

// Upload form
const uploadName = ref('Mi Dataset Biométrico')
const uploadDpi = ref(500)
const uploadFiles = ref<File[]>([])
const uploading = ref(false)

const datasetFilterOptions = computed(() => [
  { label: 'Todos los datasets', value: 0 },
  ...datasets.value.map((d) => ({
    label: `${d.name} (${d.totalCount})`,
    value: d.id
  }))
])

const subjectFilterOptions = computed(() => [
  { label: 'Todos los sujetos', value: 'ALL' },
  ...subjects.value.map((s) => ({ label: `Sujeto ${s}`, value: s }))
])

const augmentedFilterOptions = [
  { label: 'Todas las muestras', value: 'all' },
  { label: 'Solo originales', value: 'orig' },
  { label: 'Solo aumentadas', value: 'aug' }
]

const importLimitOptions = [
  { label: '24 huellas (3 sujetos · rápido)', value: 24 },
  { label: '40 huellas (5 sujetos · recomendado)', value: 40 },
  { label: '80 huellas (Set B completo)', value: 80 }
]

async function loadCatalogAndDatasets() {
  loadingCatalog.value = true
  try {
    const [cat, ds] = await Promise.all([labApi.getCatalog(), labApi.listDatasets()])
    catalog.value = cat
    datasets.value = ds
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Error', detail: String((err as Error).message), life: 4000 })
  } finally {
    loadingCatalog.value = false
  }
}

async function loadSamples() {
  loadingSamples.value = true
  try {
    const aug =
      filterAugmented.value === 'orig' ? false : filterAugmented.value === 'aug' ? true : null
    const dsParam = selectedDatasetId.value > 0 ? selectedDatasetId.value : null
    const subParam = selectedSubject.value !== 'ALL' ? selectedSubject.value : null
    const [list, subs] = await Promise.all([
      labApi.listSamples({
        datasetId: dsParam,
        augmented: aug,
        subjectCode: subParam,
        query: searchQuery.value || null
      }),
      labApi.listSubjects(dsParam)
    ])
    samples.value = list
    subjects.value = subs
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Error', detail: String((err as Error).message), life: 4000 })
  } finally {
    loadingSamples.value = false
  }
}

async function importFromCatalog(item: CatalogDatasetItem) {
  importingCode.value = item.code
  try {
    const limit = item.sourceType === 'BUNDLED' ? undefined : importMaxSamples.value
    const res = await labApi.importCatalog(item.code, limit)
    toast.add({
      severity: 'success',
      summary: `${res.dataset.name} importado`,
      detail: `${res.importedCount} nuevas · ${res.skippedDuplicates} duplicadas · ${res.durationMs} ms`,
      life: 4500
    })
    await Promise.all([loadCatalogAndDatasets(), loadSamples(), refreshOverview?.()])
    selectedDatasetId.value = res.dataset.id
    activeTab.value = 'gallery'
  } catch (err) {
    toast.add({
      severity: 'error',
      summary: 'No se pudo descargar el dataset',
      detail: String((err as Error).message),
      life: 6000
    })
  } finally {
    importingCode.value = null
  }
}

async function removeDataset(ds: DatasetDto) {
  try {
    await labApi.deleteDataset(ds.id)
    toast.add({ severity: 'info', summary: 'Dataset eliminado', detail: ds.name, life: 3000 })
    if (selectedDatasetId.value === ds.id) selectedDatasetId.value = 0
    await Promise.all([loadCatalogAndDatasets(), loadSamples(), refreshOverview?.()])
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Error', detail: String((err as Error).message), life: 4000 })
  }
}

async function openInspector(sampleId: number) {
  drawerOpen.value = true
  loadingInspector.value = true
  diagnosticLayers.value = null
  try {
    const detail = await labApi.getSample(sampleId)
    inspectedSample.value = detail
    reextractDpi.value = Math.round(detail.summary.dpi)
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Error', detail: String((err as Error).message), life: 4000 })
    drawerOpen.value = false
  } finally {
    loadingInspector.value = false
  }
}

async function loadDiagnosticLayers() {
  if (!inspectedSample.value) return
  loadingLayers.value = true
  try {
    const res = await labApi.getDiagnosticLayers(inspectedSample.value.summary.id)
    diagnosticLayers.value = res.layers
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Error en capas AFIS', detail: String((err as Error).message), life: 4000 })
  } finally {
    loadingLayers.value = false
  }
}

async function handleReextract() {
  if (!inspectedSample.value) return
  reextracting.value = true
  try {
    inspectedSample.value = await labApi.reextractSample(
      inspectedSample.value.summary.id,
      reextractDpi.value
    )
    diagnosticLayers.value = null
    toast.add({
      severity: 'success',
      summary: 'Template re-extraído',
      detail: `${inspectedSample.value.summary.minutiaCount} minucias a ${Math.round(inspectedSample.value.summary.dpi)} DPI`,
      life: 3500
    })
    await Promise.all([loadSamples(), refreshOverview?.()])
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Error', detail: String((err as Error).message), life: 4000 })
  } finally {
    reextracting.value = false
  }
}

async function handleDeleteSample(sampleId: number) {
  try {
    await labApi.deleteSample(sampleId)
    drawerOpen.value = false
    inspectedSample.value = null
    toast.add({ severity: 'info', summary: 'Muestra eliminada', life: 2500 })
    await Promise.all([loadCatalogAndDatasets(), loadSamples(), refreshOverview?.()])
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Error', detail: String((err as Error).message), life: 4000 })
  }
}

function onFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  uploadFiles.value = input.files ? Array.from(input.files) : []
}

async function submitUpload() {
  if (uploadFiles.value.length === 0) return
  uploading.value = true
  try {
    const res = await labApi.uploadDataset(uploadFiles.value, uploadName.value, uploadDpi.value)
    toast.add({
      severity: 'success',
      summary: 'Carga completada',
      detail: `${res.importedCount} muestras extraídas en "${res.dataset.name}"`,
      life: 4500
    })
    uploadFiles.value = []
    await Promise.all([loadCatalogAndDatasets(), loadSamples(), refreshOverview?.()])
    selectedDatasetId.value = res.dataset.id
    activeTab.value = 'gallery'
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Error al subir', detail: String((err as Error).message), life: 5000 })
  } finally {
    uploading.value = false
  }
}

watch([selectedDatasetId, filterAugmented, selectedSubject], () => {
  loadSamples()
})

onMounted(async () => {
  await loadCatalogAndDatasets()
  await loadSamples()
})
</script>

<template>
  <div class="stack-20">
    <Tabs v-model:value="activeTab">
      <TabList>
        <Tab value="catalog">Catálogo gratuito (FVC & Starter)</Tab>
        <Tab value="gallery">Galería de muestras ({{ samples.length }})</Tab>
        <Tab value="upload">Subir huellas o ZIP</Tab>
      </TabList>

      <TabPanels style="padding: 16px 0 0; background: transparent">
        <!-- TAB 1: PUBLIC FREE CATALOG -->
        <TabPanel value="catalog">
          <div class="stack-16">
            <div class="lab-panel row-between">
              <div>
                <h2 class="lab-panel-title">Datasets públicos gratuitos</h2>
                <p class="lab-panel-subtitle">
                  Descarga directa desde BioLab Univ. Bologna (FVC2000 / FVC2002 / FVC2004 Set B) con extracción automática de templates SourceAFIS a SQLite
                </p>
              </div>
              <div class="row-8">
                <span style="font-size: 12px; color: var(--lab-text-secondary)">Límite de descarga:</span>
                <Select
                  v-model="importMaxSamples"
                  :options="importLimitOptions"
                  optionLabel="label"
                  optionValue="value"
                  size="small"
                  style="width: 260px"
                />
              </div>
            </div>

            <div class="catalog-grid">
              <article v-for="item in catalog" :key="item.code" class="lab-panel catalog-card">
                <div class="row-between" style="align-items: flex-start">
                  <div>
                    <div class="catalog-title">{{ item.name }}</div>
                    <div class="mono catalog-meta">
                      {{ item.sensorType }} · {{ item.defaultDpi }} DPI · {{ item.resolutionHint }}
                    </div>
                  </div>
                  <span
                    class="lab-pill"
                    :class="item.installed ? 'lab-pill-success' : 'lab-pill-neutral'"
                  >
                    {{ item.installed ? `${item.installedSampleCount} en SQLite` : `${item.expectedSamples} disp.` }}
                  </span>
                </div>

                <p class="catalog-desc">{{ item.description }}</p>

                <div class="row-between" style="margin-top: auto; padding-top: 8px; border-top: 1px solid var(--lab-border)">
                  <span class="mono" style="font-size: 11px; color: var(--lab-text-muted)">
                    {{ item.licenseInfo }}
                  </span>
                  <div class="row-8">
                    <Button
                      v-if="item.installed && item.installedDatasetId"
                      size="small"
                      severity="secondary"
                      outlined
                      label="Ver"
                      @click="
                        selectedDatasetId = item.installedDatasetId;
                        activeTab = 'gallery'
                      "
                    />
                    <Button
                      size="small"
                      :label="item.installed ? 'Completar' : 'Descargar'"
                      :loading="importingCode === item.code"
                      :disabled="importingCode !== null && importingCode !== item.code"
                      @click="importFromCatalog(item)"
                    >
                      <template #icon><Download :size="14" :stroke-width="1.6" /></template>
                    </Button>
                  </div>
                </div>
              </article>
            </div>
          </div>
        </TabPanel>

        <!-- TAB 2: GALLERY -->
        <TabPanel value="gallery">
          <div class="stack-16">
            <div class="lab-panel row-between">
              <div class="row-8">
                <Select
                  v-model="selectedDatasetId"
                  :options="datasetFilterOptions"
                  optionLabel="label"
                  optionValue="value"
                  size="small"
                  style="width: 240px"
                />
                <Select
                  v-model="filterAugmented"
                  :options="augmentedFilterOptions"
                  optionLabel="label"
                  optionValue="value"
                  size="small"
                  style="width: 175px"
                />
                <Select
                  v-model="selectedSubject"
                  :options="subjectFilterOptions"
                  optionLabel="label"
                  optionValue="value"
                  size="small"
                  style="width: 170px"
                />
                <InputText
                  v-model="searchQuery"
                  placeholder="Filtrar etiqueta o transform..."
                  size="small"
                  style="width: 220px"
                  @keyup.enter="loadSamples"
                />
              </div>
              <div class="row-8">
                <Button size="small" severity="secondary" outlined @click="loadSamples" :loading="loadingSamples">
                  <template #icon><RefreshCw :size="14" :stroke-width="1.6" /></template>
                </Button>
                <Button
                  v-if="selectedDatasetId > 0"
                  size="small"
                  severity="danger"
                  outlined
                  label="Eliminar dataset"
                  @click="
                    (() => {
                      const d = datasets.find((x) => x.id === selectedDatasetId)
                      if (d) removeDataset(d)
                    })()
                  "
                >
                  <template #icon><Trash2 :size="14" :stroke-width="1.6" /></template>
                </Button>
              </div>
            </div>

            <div v-if="samples.length === 0" class="lab-panel" style="text-align: center; padding: 48px">
              <div style="font-weight: 500; margin-bottom: 6px">Sin muestras para este filtro</div>
              <div style="color: var(--lab-text-secondary); margin-bottom: 16px">
                Importa un dataset FVC gratuito desde el catálogo o sube tus propias huellas
              </div>
              <Button size="small" label="Ir al catálogo" @click="activeTab = 'catalog'" />
            </div>

            <div v-else class="specimen-grid">
              <div
                v-for="s in samples"
                :key="s.id"
                class="specimen-card"
                :class="{ selected: inspectedSample?.summary.id === s.id }"
                @click="openInspector(s.id)"
              >
                <div class="specimen-thumb-wrap">
                  <img :src="s.imageUrl" :alt="s.label" loading="lazy" />
                  <span
                    v-if="s.augmented"
                    class="lab-pill lab-pill-accent"
                    style="position: absolute; top: 8px; right: 8px; font-size: 10px"
                  >
                    AUG
                  </span>
                </div>
                <div class="specimen-card-body">
                  <div class="specimen-card-title" :title="s.label">{{ s.label }}</div>
                  <div class="specimen-card-meta">
                    {{ s.minutiaCount }} min ({{ s.endingCount }}E/{{ s.bifurcationCount }}B) · {{ Math.round(s.dpi) }} DPI
                  </div>
                  <div class="specimen-card-meta" style="color: var(--lab-accent)">
                    {{ s.augmentationSummary || `${s.datasetCode} · ${s.width}×${s.height}` }}
                  </div>
                </div>
              </div>
            </div>
          </div>
        </TabPanel>

        <!-- TAB 3: UPLOAD -->
        <TabPanel value="upload">
          <div class="lab-panel stack-16" style="max-width: 640px">
            <div>
              <h2 class="lab-panel-title">Importar imágenes locales o archivo ZIP</h2>
              <p class="lab-panel-subtitle">
                Acepta PNG, JPG, BMP, TIF/TIFF o un archivo .zip con nombres tipo 101_1.tif para agrupar sujetos automáticamente
              </p>
            </div>

            <div class="stack-12">
              <div>
                <label class="field-label">Nombre del dataset</label>
                <InputText v-model="uploadName" style="width: 100%" />
              </div>

              <div>
                <label class="field-label">Resolución DPI de extracción</label>
                <InputNumber v-model="uploadDpi" :min="150" :max="1200" suffix=" DPI" style="width: 100%" />
              </div>

              <div>
                <label class="field-label">Archivos de huellas o ZIP</label>
                <input
                  type="file"
                  multiple
                  accept=".png,.jpg,.jpeg,.bmp,.tif,.tiff,.zip"
                  class="file-input"
                  @change="onFileChange"
                />
                <div v-if="uploadFiles.length > 0" class="mono" style="font-size: 12px; color: var(--lab-accent); margin-top: 6px">
                  {{ uploadFiles.length }} archivo(s) listos para extraer
                </div>
              </div>

              <div class="row-8" style="padding-top: 4px">
                <Button
                  label="Extraer templates y guardar"
                  :disabled="uploadFiles.length === 0"
                  :loading="uploading"
                  @click="submitUpload"
                >
                  <template #icon><Upload :size="14" :stroke-width="1.6" /></template>
                </Button>
              </div>
            </div>
          </div>
        </TabPanel>
      </TabPanels>
    </Tabs>

    <!-- Sample & Template Inspector Drawer -->
    <Drawer
      v-model:visible="drawerOpen"
      position="right"
      :style="{ width: 'min(640px, 96vw)' }"
      :header="inspectedSample ? inspectedSample.summary.label : 'Inspector de huella'"
    >
      <div v-if="loadingInspector" style="padding: 24px; color: var(--lab-text-secondary)">
        Cargando template y minucias...
      </div>

      <div v-else-if="inspectedSample" class="stack-16">
        <FingerprintCanvas
          :imageSrc="inspectedSample.summary.imageUrl"
          :imageWidth="inspectedSample.summary.width"
          :imageHeight="inspectedSample.summary.height"
          :templateWidth="inspectedSample.summary.templateWidth"
          :templateHeight="inspectedSample.summary.templateHeight"
          :dpi="inspectedSample.summary.dpi"
          :minutiae="inspectedSample.minutiae"
          :layers="diagnosticLayers"
          :label="`#${inspectedSample.summary.id} · ${inspectedSample.summary.subjectCode}`"
          :maxHeight="340"
        />

        <!-- Actions bar -->
        <div class="row-8">
          <Button
            size="small"
            label="Augmentar"
            @click="router.push({ path: '/augment', query: { sampleId: String(inspectedSample.summary.id) } })"
          >
            <template #icon><SlidersHorizontal :size="14" :stroke-width="1.6" /></template>
          </Button>
          <Button
            size="small"
            severity="secondary"
            outlined
            label="Comparar 1:1"
            @click="router.push({ path: '/compare', query: { probeId: String(inspectedSample.summary.id) } })"
          >
            <template #icon><GitCompareArrows :size="14" :stroke-width="1.6" /></template>
          </Button>
          <Button
            size="small"
            severity="secondary"
            outlined
            label="Buscar 1:N"
            @click="router.push({ path: '/search', query: { probeId: String(inspectedSample.summary.id) } })"
          >
            <template #icon><Search :size="14" :stroke-width="1.6" /></template>
          </Button>
          <Button
            size="small"
            severity="secondary"
            outlined
            label="Capas AFIS"
            :loading="loadingLayers"
            @click="loadDiagnosticLayers"
          >
            <template #icon><Layers :size="14" :stroke-width="1.6" /></template>
          </Button>
        </div>

        <!-- Template Metadata -->
        <div class="lab-panel stack-12">
          <div class="row-between">
            <span class="lab-panel-title" style="font-size: 14px">Template CBOR SourceAFIS</span>
            <span class="mono" style="font-size: 12px; color: var(--lab-text-muted)">
              v{{ inspectedSample.summary.templateVersion }}
            </span>
          </div>

          <div class="meta-grid mono">
            <div><span class="meta-k">Minucias</span><strong>{{ inspectedSample.summary.minutiaCount }}</strong></div>
            <div><span class="meta-k">Terminaciones</span><strong>{{ inspectedSample.summary.endingCount }}</strong></div>
            <div><span class="meta-k">Bifurcaciones</span><strong>{{ inspectedSample.summary.bifurcationCount }}</strong></div>
            <div><span class="meta-k">CBOR</span><strong>{{ formatBytes(inspectedSample.templateByteSize) }}</strong></div>
            <div><span class="meta-k">Memoria</span><strong>{{ formatBytes(inspectedSample.summary.templateMemoryBytes) }}</strong></div>
            <div><span class="meta-k">Extracción</span><strong>{{ inspectedSample.summary.extractionTimeMs }} ms</strong></div>
          </div>

          <div class="hex-box mono">{{ inspectedSample.templateHexPreview }}</div>

          <div class="row-12" style="padding-top: 8px; border-top: 1px solid var(--lab-border)">
            <div style="width: 132px; flex-shrink: 0">
              <InputNumber v-model="reextractDpi" :min="150" :max="1200" size="small" suffix=" DPI" />
            </div>
            <Button
              size="small"
              severity="secondary"
              outlined
              label="Re-extraer a este DPI"
              :loading="reextracting"
              @click="handleReextract"
            />
            <Button
              size="small"
              severity="danger"
              text
              label="Eliminar"
              style="margin-left: auto"
              @click="handleDeleteSample(inspectedSample.summary.id)"
            >
              <template #icon><Trash2 :size="14" :stroke-width="1.6" /></template>
            </Button>
          </div>
        </div>

        <!-- Augmented Variants -->
        <div v-if="inspectedSample.augmentedVariants.length > 0" class="lab-panel stack-12">
          <div class="lab-panel-title" style="font-size: 14px">
            Variantes aumentadas derivadas ({{ inspectedSample.augmentedVariants.length }})
          </div>
          <div class="stack-12" style="gap: 8px">
            <div
              v-for="v in inspectedSample.augmentedVariants"
              :key="v.id"
              class="row-between variant-row"
            >
              <div>
                <div style="font-size: 13px; font-weight: 500">{{ v.label }}</div>
                <div class="mono" style="font-size: 11px; color: var(--lab-text-muted)">
                  {{ v.augmentationSummary }} · {{ v.minutiaCount }} min
                </div>
              </div>
              <Button
                size="small"
                text
                label="Comparar con original"
                @click="
                  router.push({
                    path: '/compare',
                    query: { probeId: String(v.id), candidateId: String(inspectedSample.summary.id) }
                  })
                "
              />
            </div>
          </div>
        </div>
      </div>
    </Drawer>
  </div>
</template>

<style scoped>
.catalog-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(360px, 1fr));
  gap: 16px;
}

.catalog-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.catalog-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--lab-text);
}

.catalog-meta {
  font-size: 11px;
  color: var(--lab-text-muted);
  margin-top: 2px;
}

.catalog-desc {
  margin: 0;
  font-size: 13px;
  color: var(--lab-text-secondary);
  line-height: 1.45;
}

.field-label {
  display: block;
  font-size: 12px;
  font-weight: 500;
  color: var(--lab-text-secondary);
  margin-bottom: 6px;
}

.file-input {
  width: 100%;
  padding: 12px;
  border: 1px dashed var(--lab-border-strong);
  border-radius: var(--lab-radius-control);
  background: var(--lab-surface-subtle);
  color: var(--lab-text);
  font-size: 13px;
}

.meta-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  font-size: 12px;
}

.meta-k {
  display: block;
  font-size: 11px;
  color: var(--lab-text-muted);
}

.hex-box {
  background: var(--lab-surface-subtle);
  border: 1px solid var(--lab-border);
  border-radius: 6px;
  padding: 8px 10px;
  font-size: 11px;
  color: var(--lab-text-secondary);
  word-break: break-all;
}

.variant-row {
  padding: 8px 10px;
  background: var(--lab-surface-subtle);
  border-radius: 8px;
}
</style>
