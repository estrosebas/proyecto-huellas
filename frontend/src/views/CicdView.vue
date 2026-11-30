<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useToast } from 'primevue/usetoast'
import Button from 'primevue/button'
import Select from 'primevue/select'
import InputText from 'primevue/inputtext'
import DataTable from 'primevue/datatable'
import Column from 'primevue/column'
import Tabs from 'primevue/tabs'
import TabList from 'primevue/tablist'
import Tab from 'primevue/tab'
import TabPanels from 'primevue/tabpanels'
import TabPanel from 'primevue/tabpanel'
import {
  CheckCircle2,
  Clock,
  Download,
  FileCode2,
  GitBranch,
  Play,
  ShieldAlert,
  SkipForward,
  Terminal,
  Trash2,
  XCircle
} from 'lucide-vue-next'
import { labApi } from '@/api/labApi'
import type { CicdMetadataDto, CicdRunDto, CicdStageDto } from '@/types/lab'

const toast = useToast()

const metadata = ref<CicdMetadataDto | null>(null)
const runs = ref<CicdRunDto[]>([])
const activeRun = ref<CicdRunDto | null>(null)
const selectedStageKey = ref<string>('backend-tests')
const activeTab = ref('history')
const selectedWorkflowFile = ref('.github/workflows/ci.yml')

// Trigger form state
const pipelineType = ref<'CI' | 'RELEASE_CD'>('CI')
const scenario = ref<string>('GREEN_PASS')
const branchOrTag = ref<string>('main')
const commitMessage = ref<string>('feat(lab): validate SourceAFIS templates & single JAR')
const triggeredBy = ref<string>('profesor-evaluador')

// Live progressive animation state
const animating = ref(false)
const revealedStageCount = ref(99)

const pipelineOptions = [
  { label: 'CI — Build, Tests & Fat JAR Smoke', value: 'CI' },
  { label: 'CD — Release Tag & SHA-256 Artifact', value: 'RELEASE_CD' }
]

const scenarioOptions = computed(() =>
  (metadata.value?.scenarios || []).map((s) => ({
    label: s.name,
    value: s.code
  }))
)

const displayedStages = computed<CicdStageDto[]>(() => {
  if (!activeRun.value) return []
  return activeRun.value.stages.map((st, idx) => {
    if (!animating.value) return st
    if (idx < revealedStageCount.value) return st
    if (idx === revealedStageCount.value) {
      return { ...st, status: 'RUNNING' as const }
    }
    return { ...st, status: 'PENDING' as const }
  })
})

const selectedStage = computed<CicdStageDto | null>(() => {
  const list = displayedStages.value
  if (list.length === 0) return null
  return list.find((s) => s.key === selectedStageKey.value) || list[0]
})

const selectedWorkflow = computed(() => {
  const list = metadata.value?.workflows || []
  return list.find((w) => w.fileName === selectedWorkflowFile.value) || list[0] || null
})

async function loadAll() {
  try {
    const [meta, list] = await Promise.all([labApi.getCicdMetadata(), labApi.listCicdRuns()])
    metadata.value = meta
    runs.value = list
    if (!activeRun.value && list.length > 0) {
      selectRun(list[0])
    }
  } catch (err) {
    toast.add({ severity: 'error', summary: 'Error CI/CD', detail: String((err as Error).message), life: 4000 })
  }
}

function selectRun(run: CicdRunDto) {
  animating.value = false
  revealedStageCount.value = 99
  activeRun.value = run
  const failed = run.stages.find((s) => s.status === 'FAILED')
  selectedStageKey.value = failed ? failed.key : run.stages[2]?.key || run.stages[0]?.key || ''
}

async function runPreset(opts: {
  pipelineType: 'CI' | 'RELEASE_CD'
  triggerEvent: string
  branchOrTag: string
  commitMessage: string
  scenario: string
}) {
  pipelineType.value = opts.pipelineType
  branchOrTag.value = opts.branchOrTag
  commitMessage.value = opts.commitMessage
  scenario.value = opts.scenario
  await executeTrigger(opts.triggerEvent)
}

async function executeTrigger(explicitEvent?: string) {
  if (animating.value) return
  try {
    const created = await labApi.triggerCicdRun({
      pipelineType: pipelineType.value,
      triggerEvent: explicitEvent || (pipelineType.value === 'RELEASE_CD' ? 'tag_release' : 'push'),
      branchOrTag: branchOrTag.value,
      commitMessage: commitMessage.value,
      scenario: scenario.value,
      triggeredBy: triggeredBy.value
    })
    runs.value = [created, ...runs.value]
    activeRun.value = created
    animating.value = true
    revealedStageCount.value = 0

    for (let i = 0; i < created.stages.length; i++) {
      selectedStageKey.value = created.stages[i].key
      await new Promise((resolve) => setTimeout(resolve, 260))
      revealedStageCount.value = i + 1
    }
    animating.value = false

    toast.add({
      severity: created.status === 'PASSED' ? 'success' : 'error',
      summary: `Pipeline #${created.runNumber} ${created.status === 'PASSED' ? 'exitoso' : 'bloqueado (FAILED)'}`,
      detail: `${created.pipelineType} · ${created.branchOrTag} · ${created.durationMs} ms`,
      life: 4500
    })
  } catch (err) {
    animating.value = false
    toast.add({ severity: 'error', summary: 'Error al simular pipeline', detail: String((err as Error).message), life: 4500 })
  }
}

function downloadBuildReport() {
  if (!activeRun.value) return
  const blob = new Blob([JSON.stringify(activeRun.value, null, 2)], { type: 'application/json' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = `fingerlab-cicd-run-${activeRun.value.runNumber}.json`
  a.click()
  URL.revokeObjectURL(url)
}

async function removeRun(id: number) {
  await labApi.deleteCicdRun(id)
  runs.value = runs.value.filter((r) => r.id !== id)
  if (activeRun.value?.id === id) {
    activeRun.value = runs.value[0] || null
  }
  toast.add({ severity: 'info', summary: 'Ejecución eliminada', life: 2200 })
}

async function clearHistory() {
  await labApi.clearCicdRuns()
  runs.value = []
  activeRun.value = null
  toast.add({ severity: 'info', summary: 'Historial CI/CD limpiado', life: 2500 })
}

onMounted(loadAll)
</script>

<template>
  <div class="stack-20">
    <!-- Honest Academic Mock Disclaimer -->
    <section class="lab-panel mock-banner">
      <div class="row-between">
        <div class="row-12">
          <span class="lab-pill lab-pill-warning">MOCK INTERACTIVO</span>
          <div>
            <div style="font-weight: 600; font-size: 14px">Simulador de Pipeline CI/CD para evaluación docente</div>
            <div style="font-size: 12px; color: var(--lab-text-secondary)">
              {{ metadata?.disclaimer }}
            </div>
          </div>
        </div>
        <span class="mono" style="font-size: 12px; color: var(--lab-text-muted)">
          {{ runs.length }} ejecución(es) en SQLite
        </span>
      </div>
    </section>

    <!-- Trigger Console -->
    <section class="lab-panel stack-16">
      <div class="row-between">
        <div>
          <h2 class="lab-panel-title">Disparar pipeline simulado</h2>
          <p class="lab-panel-subtitle">Usa un escenario rápido de evaluación o personaliza rama, tipo y fallo</p>
        </div>
      </div>

      <!-- 1-Click Professor Demo Presets -->
      <div class="preset-grid">
        <button
          type="button"
          class="demo-trigger-card pass"
          :disabled="animating"
          @click="
            runPreset({
              pipelineType: 'CI',
              triggerEvent: 'push',
              branchOrTag: 'main',
              commitMessage: 'feat(afis): verify SourceAFIS 1:N & dark lab build',
              scenario: 'GREEN_PASS'
            })
          "
        >
          <div class="row-between">
            <span class="demo-title">Push a main (Green Build)</span>
            <CheckCircle2 :size="15" style="color: var(--lab-success)" />
          </div>
          <div class="demo-desc">Ejecuta las 6 etapas + sonda biométrica real SourceAFIS</div>
        </button>

        <button
          type="button"
          class="demo-trigger-card pass"
          :disabled="animating"
          @click="
            runPreset({
              pipelineType: 'RELEASE_CD',
              triggerEvent: 'tag_release',
              branchOrTag: 'v0.2.0',
              commitMessage: 'release(cd): publish fingerlab-0.2.0.jar + sha256',
              scenario: 'GREEN_PASS'
            })
          "
        >
          <div class="row-between">
            <span class="demo-title">Release CD Tag v0.2.0</span>
            <Download :size="15" style="color: var(--lab-accent)" />
          </div>
          <div class="demo-desc">Simula empaquetado Fat JAR único + publicación con checksum</div>
        </button>

        <button
          type="button"
          class="demo-trigger-card fail"
          :disabled="animating"
          @click="
            runPreset({
              pipelineType: 'CI',
              triggerEvent: 'pull_request',
              branchOrTag: 'feat/experimental-threshold',
              commitMessage: 'test: simulate biometric regression in rotation test',
              scenario: 'FAIL_BIOMETRIC_TEST'
            })
          "
        >
          <div class="row-between">
            <span class="demo-title">Fallo test biométrico (Red)</span>
            <ShieldAlert :size="15" style="color: var(--lab-danger)" />
          </div>
          <div class="demo-desc">Demuestra Quality Gate deteniendo el JAR ante caída de score</div>
        </button>

        <button
          type="button"
          class="demo-trigger-card fail"
          :disabled="animating"
          @click="
            runPreset({
              pipelineType: 'CI',
              triggerEvent: 'pull_request',
              branchOrTag: 'fix/ui-canvas',
              commitMessage: 'fix(ui): simulate TypeScript strict failure in CI',
              scenario: 'FAIL_FRONTEND_TYPECHECK'
            })
          "
        >
          <div class="row-between">
            <span class="demo-title">Fallo TypeScript (Vue)</span>
            <XCircle :size="15" style="color: var(--lab-danger)" />
          </div>
          <div class="demo-desc">Aborta desde vue-tsc antes de compilar backend y JAR</div>
        </button>
      </div>

      <!-- Custom Controls -->
      <div class="custom-trigger-row">
        <div style="min-width: 220px">
          <label class="field-lbl">Workflow</label>
          <Select v-model="pipelineType" :options="pipelineOptions" optionLabel="label" optionValue="value" size="small" style="width: 100%" />
        </div>
        <div style="min-width: 240px; flex: 1">
          <label class="field-lbl">Escenario</label>
          <Select v-model="scenario" :options="scenarioOptions" optionLabel="label" optionValue="value" size="small" style="width: 100%" />
        </div>
        <div style="width: 150px">
          <label class="field-lbl">Rama o Tag</label>
          <InputText v-model="branchOrTag" size="small" style="width: 100%" />
        </div>
        <div style="min-width: 220px; flex: 1.2">
          <label class="field-lbl">Mensaje de commit</label>
          <InputText v-model="commitMessage" size="small" style="width: 100%" />
        </div>
        <div style="align-self: flex-end">
          <Button label="Ejecutar mock" size="small" :loading="animating" @click="executeTrigger()">
            <template #icon><Play :size="14" :stroke-width="1.6" /></template>
          </Button>
        </div>
      </div>
    </section>

    <!-- Active Pipeline Visualizer + Live Terminal Log -->
    <section v-if="activeRun" class="lab-panel stack-16">
      <div class="row-between">
        <div class="row-12">
          <span
            class="lab-pill"
            :class="
              animating
                ? 'lab-pill-warning'
                : activeRun.status === 'PASSED'
                  ? 'lab-pill-success'
                  : 'lab-pill-danger'
            "
          >
            {{ animating ? 'RUNNING' : activeRun.status }}
          </span>
          <div>
            <div style="font-weight: 600; font-size: 15px">
              Run #{{ activeRun.runNumber }} · {{ activeRun.pipelineType }}
              <span class="mono" style="font-size: 12px; color: var(--lab-accent); margin-left: 8px">
                <GitBranch :size="12" style="vertical-align: -1px" /> {{ activeRun.branchOrTag }} @ {{ activeRun.commitSha }}
              </span>
            </div>
            <div style="font-size: 12px; color: var(--lab-text-secondary)">
              {{ activeRun.commitMessage }} · por <span class="mono">{{ activeRun.triggeredBy }}</span> · {{ activeRun.durationMs }} ms
            </div>
          </div>
        </div>

        <div class="row-8">
          <Button size="small" severity="secondary" outlined label="Reporte JSON" @click="downloadBuildReport">
            <template #icon><Download :size="14" :stroke-width="1.6" /></template>
          </Button>
        </div>
      </div>

      <!-- Horizontal 6-Stage Pipeline Graph -->
      <div class="stages-track">
        <button
          v-for="stage in displayedStages"
          :key="stage.key"
          type="button"
          class="stage-node"
          :class="[
            `st-${stage.status.toLowerCase()}`,
            { active: selectedStage?.key === stage.key }
          ]"
          @click="selectedStageKey = stage.key"
        >
          <div class="row-between" style="width: 100%">
            <span class="mono" style="font-size: 11px; color: var(--lab-text-muted)">0{{ stage.order }} · {{ stage.job }}</span>
            <CheckCircle2 v-if="stage.status === 'PASSED'" :size="15" style="color: var(--lab-success)" />
            <XCircle v-else-if="stage.status === 'FAILED'" :size="15" style="color: var(--lab-danger)" />
            <SkipForward v-else-if="stage.status === 'SKIPPED'" :size="15" style="color: var(--lab-text-muted)" />
            <Clock v-else :size="15" style="color: var(--lab-warning)" />
          </div>
          <div class="stage-name">{{ stage.name }}</div>
          <div class="mono stage-ms">{{ stage.durationMs > 0 ? `${stage.durationMs} ms` : stage.status }}</div>
        </button>
      </div>

      <!-- Selected Stage Terminal Console -->
      <div v-if="selectedStage" class="terminal-box">
        <div class="terminal-header mono">
          <span class="row-8" style="gap: 6px">
            <Terminal :size="13" />
            <span>{{ selectedStage.name }} ({{ selectedStage.job }})</span>
          </span>
          <span>{{ selectedStage.summary }}</span>
        </div>
        <div class="terminal-body mono">
          <div v-for="(line, idx) in selectedStage.logs" :key="idx" class="terminal-line">
            <span class="line-no">{{ String(idx + 1).padStart(2, '0') }}</span>
            <span
              :class="{
                'log-err': line.includes('FAILED') || line.includes('error ') || line.includes('AssertionFailedError'),
                'log-ok': line.includes('PASSED') || line.includes('200 OK') || line.includes('LIVE LOCAL PROBE')
              }"
            >
              {{ line }}
            </span>
          </div>
        </div>
      </div>

      <!-- Artifact Output Card -->
      <div v-if="!animating && activeRun.artifactName" class="artifact-bar mono">
        <div>
          <span style="color: var(--lab-text-muted)">Artefacto generado:</span>
          <strong style="color: var(--lab-accent); margin-left: 8px">{{ activeRun.artifactName }}</strong>
        </div>
        <div style="font-size: 11px; color: var(--lab-text-secondary)">
          SHA-256: {{ activeRun.artifactSha256 }}
        </div>
      </div>
    </section>

    <!-- History & Real Workflow YAML Tabs -->
    <Tabs v-model:value="activeTab">
      <TabList>
        <Tab value="history">Historial de ejecuciones ({{ runs.length }})</Tab>
        <Tab value="yaml">Definición real GitHub Actions (.github/workflows)</Tab>
      </TabList>

      <TabPanels style="padding: 16px 0 0; background: transparent">
        <TabPanel value="history">
          <section class="lab-panel stack-12">
            <div class="row-between">
              <div class="lab-panel-title" style="font-size: 14px">Ejecuciones persistidas en SQLite</div>
              <Button
                v-if="runs.length > 0"
                size="small"
                severity="danger"
                text
                label="Limpiar historial"
                @click="clearHistory"
              >
                <template #icon><Trash2 :size="14" :stroke-width="1.6" /></template>
              </Button>
            </div>

            <DataTable :value="runs" size="small" stripedRows emptyMessage="Aún no hay ejecuciones registradas">
              <Column field="runNumber" header="Run" style="width: 70px">
                <template #body="{ data }"><span class="mono">#{{ data.runNumber }}</span></template>
              </Column>
              <Column field="status" header="Estado" style="width: 105px">
                <template #body="{ data }">
                  <span class="lab-pill" :class="data.status === 'PASSED' ? 'lab-pill-success' : 'lab-pill-danger'">
                    {{ data.status }}
                  </span>
                </template>
              </Column>
              <Column header="Pipeline / Rama">
                <template #body="{ data }">
                  <div style="font-weight: 500">{{ data.commitMessage }}</div>
                  <div class="mono" style="font-size: 11px; color: var(--lab-text-muted)">
                    {{ data.pipelineType }} · {{ data.triggerEvent }} · {{ data.branchOrTag }} @ {{ data.commitSha }}
                  </div>
                </template>
              </Column>
              <Column field="scenario" header="Escenario" style="width: 190px">
                <template #body="{ data }">
                  <span class="mono" style="font-size: 11px">{{ data.scenario }}</span>
                </template>
              </Column>
              <Column field="durationMs" header="Duración" style="width: 95px">
                <template #body="{ data }"><span class="mono">{{ data.durationMs }} ms</span></template>
              </Column>
              <Column header="" style="width: 140px; text-align: right">
                <template #body="{ data }">
                  <div class="row-8" style="justify-content: flex-end">
                    <Button size="small" text label="Ver" @click="selectRun(data)" />
                    <Button size="small" severity="danger" text @click="removeRun(data.id)">
                      <template #icon><Trash2 :size="13" :stroke-width="1.6" /></template>
                    </Button>
                  </div>
                </template>
              </Column>
            </DataTable>
          </section>
        </TabPanel>

        <TabPanel value="yaml">
          <section class="lab-panel stack-12">
            <div class="row-between">
              <div class="row-8">
                <Button
                  v-for="wf in metadata?.workflows || []"
                  :key="wf.fileName"
                  size="small"
                  :severity="selectedWorkflowFile === wf.fileName ? 'primary' : 'secondary'"
                  :outlined="selectedWorkflowFile !== wf.fileName"
                  :label="wf.fileName"
                  @click="selectedWorkflowFile = wf.fileName"
                >
                  <template #icon><FileCode2 :size="14" :stroke-width="1.6" /></template>
                </Button>
              </div>
              <span v-if="selectedWorkflow" class="mono" style="font-size: 11px; color: var(--lab-text-muted)">
                {{ selectedWorkflow.triggerSummary }}
              </span>
            </div>

            <pre v-if="selectedWorkflow" class="yaml-code mono">{{ selectedWorkflow.yamlContent }}</pre>
          </section>
        </TabPanel>
      </TabPanels>
    </Tabs>
  </div>
</template>

<style scoped>
.mock-banner {
  border-color: rgba(245, 158, 11, 0.35);
}

.preset-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.demo-trigger-card {
  display: flex;
  flex-direction: column;
  gap: 6px;
  text-align: left;
  padding: 12px;
  border-radius: var(--lab-radius-control);
  background: var(--lab-surface-subtle);
  border: 1px solid var(--lab-border);
  color: var(--lab-text);
  cursor: pointer;
  font-family: var(--lab-font-sans);
  transition: border-color 140ms ease, background-color 140ms ease;
}

.demo-trigger-card.pass:hover:not(:disabled) {
  border-color: var(--lab-accent);
  background: var(--lab-surface);
}

.demo-trigger-card.fail:hover:not(:disabled) {
  border-color: var(--lab-danger);
  background: var(--lab-surface);
}

.demo-trigger-card:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.demo-title {
  font-size: 13px;
  font-weight: 600;
}

.demo-desc {
  font-size: 12px;
  color: var(--lab-text-secondary);
  line-height: 1.4;
}

.custom-trigger-row {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  padding-top: 12px;
  border-top: 1px solid var(--lab-border);
}

.field-lbl {
  display: block;
  font-size: 11px;
  font-weight: 500;
  color: var(--lab-text-muted);
  margin-bottom: 4px;
}

.stages-track {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 10px;
}

.stage-node {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
  padding: 12px;
  border-radius: var(--lab-radius-control);
  background: var(--lab-surface-subtle);
  border: 1px solid var(--lab-border);
  color: var(--lab-text);
  text-align: left;
  cursor: pointer;
  font-family: var(--lab-font-sans);
  transition: border-color 140ms ease;
}

.stage-node.active {
  border-color: var(--lab-accent);
  box-shadow: inset 0 0 0 1px var(--lab-accent);
}

.stage-node.st-failed {
  border-color: rgba(251, 113, 133, 0.55);
}

.stage-node.st-skipped {
  opacity: 0.58;
}

.stage-name {
  font-size: 12px;
  font-weight: 600;
  line-height: 1.3;
}

.stage-ms {
  font-size: 11px;
  color: var(--lab-text-muted);
  margin-top: auto;
}

.terminal-box {
  border: 1px solid var(--lab-border-strong);
  border-radius: var(--lab-radius-control);
  overflow: hidden;
  background: #07090d;
}

.terminal-header {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding: 8px 12px;
  background: #10151f;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  font-size: 11px;
  color: #cbd5e1;
}

.terminal-body {
  padding: 12px;
  font-size: 12px;
  color: #e2e8f0;
  display: flex;
  flex-direction: column;
  gap: 4px;
  overflow-x: auto;
}

.terminal-line {
  display: flex;
  gap: 12px;
  white-space: pre-wrap;
  word-break: break-word;
}

.line-no {
  color: #475569;
  user-select: none;
  flex-shrink: 0;
}

.log-ok {
  color: #34d399;
}

.log-err {
  color: #fb7185;
}

.artifact-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding: 10px 14px;
  border-radius: var(--lab-radius-control);
  background: var(--lab-surface-subtle);
  border: 1px solid var(--lab-border);
  font-size: 12px;
}

.yaml-code {
  margin: 0;
  padding: 14px;
  border-radius: var(--lab-radius-control);
  background: #07090d;
  color: #cbd5e1;
  border: 1px solid var(--lab-border-strong);
  font-size: 12px;
  line-height: 1.5;
  overflow-x: auto;
  max-height: 440px;
}

@media (max-width: 1180px) {
  .preset-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .stages-track {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .preset-grid,
  .stages-track {
    grid-template-columns: 1fr;
  }
}
</style>
