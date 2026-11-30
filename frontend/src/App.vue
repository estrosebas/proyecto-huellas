<script setup lang="ts">
import { computed, onMounted, provide, ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute } from 'vue-router'
import Button from 'primevue/button'
import Toast from 'primevue/toast'
import ConfirmDialog from 'primevue/confirmdialog'
import {
  Activity,
  Database,
  Fingerprint,
  FlaskConical,
  GitCompareArrows,
  LayoutGrid,
  Moon,
  Search,
  SlidersHorizontal,
  Sun,
  Workflow
} from 'lucide-vue-next'
import { formatBytes, labApi } from '@/api/labApi'
import type { LabOverviewDto } from '@/types/lab'

const route = useRoute()
const overview = ref<LabOverviewDto | null>(null)
const darkMode = ref(true)

const pageTitle = computed(() => String(route.meta.title || 'FingerLab'))

async function refreshOverview() {
  try {
    overview.value = await labApi.getOverview()
  } catch {
    // Non-blocking telemetry refresh
  }
}

function toggleTheme() {
  darkMode.value = !darkMode.value
  document.documentElement.classList.toggle('dark-lab', darkMode.value)
  localStorage.setItem('fingerlab-theme', darkMode.value ? 'dark' : 'light')
}

provide('refreshOverview', refreshOverview)
provide('labOverview', overview)

watch(
  () => route.path,
  () => {
    refreshOverview()
  }
)

onMounted(() => {
  const saved = localStorage.getItem('fingerlab-theme')
  darkMode.value = saved !== 'light'
  document.documentElement.classList.toggle('dark-lab', darkMode.value)
  refreshOverview()
})
</script>

<template>
  <Toast position="bottom-right" />
  <ConfirmDialog />

  <div class="lab-shell">
    <aside class="lab-sidebar">
      <div>
        <div class="lab-brand">
          <div class="lab-brand-mark" aria-hidden="true">
            <Fingerprint :size="16" :stroke-width="1.8" />
          </div>
          <div>
            <div class="lab-brand-title">FingerLab</div>
            <div class="lab-brand-sub">SourceAFIS · SQLite</div>
          </div>
        </div>

        <nav aria-label="Navegación principal">
          <div class="lab-nav-group">
            <div class="lab-nav-label">Inventario</div>
            <RouterLink to="/" class="lab-nav-item" :class="{ active: route.path === '/' }">
              <LayoutGrid :size="16" :stroke-width="1.6" />
              <span>Resumen</span>
            </RouterLink>
            <RouterLink
              to="/datasets"
              class="lab-nav-item"
              :class="{ active: route.path === '/datasets' }"
            >
              <Database :size="16" :stroke-width="1.6" />
              <span>Datasets y muestras</span>
            </RouterLink>
          </div>

          <div class="lab-nav-group">
            <div class="lab-nav-label">Experimentación</div>
            <RouterLink
              to="/augment"
              class="lab-nav-item"
              :class="{ active: route.path === '/augment' }"
            >
              <SlidersHorizontal :size="16" :stroke-width="1.6" />
              <span>Augmentación</span>
            </RouterLink>
            <RouterLink
              to="/compare"
              class="lab-nav-item"
              :class="{ active: route.path === '/compare' }"
            >
              <GitCompareArrows :size="16" :stroke-width="1.6" />
              <span>Comparador 1:1</span>
            </RouterLink>
            <RouterLink
              to="/search"
              class="lab-nav-item"
              :class="{ active: route.path === '/search' }"
            >
              <Search :size="16" :stroke-width="1.6" />
              <span>Búsqueda 1:N</span>
            </RouterLink>
            <RouterLink
              to="/experiments"
              class="lab-nav-item"
              :class="{ active: route.path === '/experiments' }"
            >
              <FlaskConical :size="16" :stroke-width="1.6" />
              <span>Benchmarks</span>
            </RouterLink>
          </div>

          <div class="lab-nav-group">
            <div class="lab-nav-label">DevOps y entrega</div>
            <RouterLink
              to="/cicd"
              class="lab-nav-item"
              :class="{ active: route.path === '/cicd' }"
            >
              <Workflow :size="16" :stroke-width="1.6" />
              <span>CI/CD Pipeline</span>
            </RouterLink>
          </div>
        </nav>
      </div>

      <div class="lab-sidebar-footer">
        <div class="lab-telemetry-box">
          <div class="lab-telemetry-row">
            <span class="row-8" style="gap: 6px">
              <span class="status-dot" />
              <span>SQLite embebido</span>
            </span>
            <span class="mono">{{ overview ? formatBytes(overview.databaseSizeBytes) : '—' }}</span>
          </div>
          <div class="lab-telemetry-row">
            <span>Muestras</span>
            <span class="mono">
              {{ overview ? overview.totalSamples : 0 }}
              <span v-if="overview && overview.augmentedSamples > 0" style="color: var(--lab-accent)">
                (+{{ overview.augmentedSamples }} aug)
              </span>
            </span>
          </div>
          <div class="lab-telemetry-row">
            <span>Datasets</span>
            <span class="mono">{{ overview ? overview.totalDatasets : 0 }}</span>
          </div>
          <div class="lab-telemetry-row">
            <span>Templates CBOR</span>
            <span class="mono">{{ overview ? formatBytes(overview.totalTemplateMemoryBytes) : '—' }}</span>
          </div>
        </div>
      </div>
    </aside>

    <div class="lab-main">
      <header class="lab-topbar">
        <h1 class="lab-topbar-title">{{ pageTitle }}</h1>
        <div class="lab-topbar-meta">
          <span v-if="overview" class="lab-pill lab-pill-neutral">
            <Activity :size="13" :stroke-width="1.6" />
            <span>AFIS {{ overview.sourceAfisVersion }} · {{ overview.defaultDpi }} DPI</span>
          </span>
          <Button
            severity="secondary"
            text
            rounded
            size="small"
            style="color: var(--lab-text-secondary)"
            :aria-label="darkMode ? 'Activar tema claro' : 'Activar tema oscuro'"
            @click="toggleTheme"
          >
            <template #icon>
              <Sun v-if="darkMode" :size="16" :stroke-width="1.6" />
              <Moon v-else :size="16" :stroke-width="1.6" />
            </template>
          </Button>
        </div>
      </header>

      <main class="lab-content">
        <RouterView />
      </main>
    </div>
  </div>
</template>
