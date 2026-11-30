import type {
  AugmentationConfig,
  AugmentationPreset,
  AugmentationPreviewResponse,
  AugmentationSweepResponse,
  CatalogDatasetItem,
  CicdMetadataDto,
  CicdRunDto,
  CompareResponse,
  DatasetBenchmarkResponse,
  DatasetDto,
  DatasetImportResult,
  DiagnosticLayersResult,
  ExperimentDetailDto,
  ExperimentSummaryDto,
  IdentifyResponse,
  LabOverviewDto,
  SampleDetailDto,
  SampleSummaryDto,
  SaveAugmentationResponse
} from '@/types/lab'

async function request<T>(url: string, options?: RequestInit): Promise<T> {
  const response = await fetch(url, {
    headers: options?.body instanceof FormData ? undefined : { 'Content-Type': 'application/json' },
    ...options
  })
  if (!response.ok) {
    let message = `HTTP ${response.status}`
    try {
      const payload = await response.json()
      message = payload.error || payload.message || message
    } catch {
      // ignore parse failure
    }
    throw new Error(message)
  }
  if (response.status === 204) {
    return undefined as T
  }
  return response.json() as Promise<T>
}

export const labApi = {
  getOverview: () => request<LabOverviewDto>('/api/lab/overview'),

  getCatalog: () => request<CatalogDatasetItem[]>('/api/lab/catalog'),

  importCatalog: (code: string, maxSamples?: number) => {
    const qs = maxSamples ? `?maxSamples=${encodeURIComponent(maxSamples)}` : ''
    return request<DatasetImportResult>(`/api/lab/catalog/${encodeURIComponent(code)}/import${qs}`, {
      method: 'POST'
    })
  },

  listDatasets: () => request<DatasetDto[]>('/api/lab/datasets'),

  uploadDataset: (files: File[], datasetName: string, dpi: number) => {
    const form = new FormData()
    files.forEach((f) => form.append('files', f))
    form.append('datasetName', datasetName)
    form.append('dpi', String(dpi))
    return request<DatasetImportResult>('/api/lab/datasets/upload', {
      method: 'POST',
      body: form
    })
  },

  deleteDataset: (id: number) =>
    request<void>(`/api/lab/datasets/${id}`, { method: 'DELETE' }),

  listSamples: (params?: {
    datasetId?: number | null
    augmented?: boolean | null
    subjectCode?: string | null
    query?: string | null
  }) => {
    const sp = new URLSearchParams()
    if (params?.datasetId) sp.set('datasetId', String(params.datasetId))
    if (params?.augmented !== null && params?.augmented !== undefined) {
      sp.set('augmented', String(params.augmented))
    }
    if (params?.subjectCode) sp.set('subjectCode', params.subjectCode)
    if (params?.query) sp.set('query', params.query)
    const q = sp.toString()
    return request<SampleSummaryDto[]>(`/api/lab/samples${q ? `?${q}` : ''}`)
  },

  listSubjects: (datasetId?: number | null) => {
    const q = datasetId ? `?datasetId=${datasetId}` : ''
    return request<string[]>(`/api/lab/samples/subjects${q}`)
  },

  getSample: (id: number) => request<SampleDetailDto>(`/api/lab/samples/${id}`),

  getDiagnosticLayers: (id: number) =>
    request<DiagnosticLayersResult>(`/api/lab/samples/${id}/layers`),

  reextractSample: (id: number, dpi: number) =>
    request<SampleDetailDto>(`/api/lab/samples/${id}/reextract`, {
      method: 'POST',
      body: JSON.stringify({ dpi })
    }),

  deleteSample: (id: number) =>
    request<void>(`/api/lab/samples/${id}`, { method: 'DELETE' }),

  getAugmentationPresets: () => request<AugmentationPreset[]>('/api/lab/augment/presets'),

  previewAugmentation: (payload: {
    sampleId?: number | null
    imageBase64?: string | null
    dpi?: number
    threshold?: number
    config: AugmentationConfig
  }) =>
    request<AugmentationPreviewResponse>('/api/lab/augment/preview', {
      method: 'POST',
      body: JSON.stringify(payload)
    }),

  saveAugmentedVariant: (payload: {
    sampleId: number
    customLabel?: string | null
    dpi?: number
    threshold?: number
    config: AugmentationConfig
  }) =>
    request<SaveAugmentationResponse>('/api/lab/augment/save', {
      method: 'POST',
      body: JSON.stringify(payload)
    }),

  compareOneToOne: (payload: {
    probeSampleId?: number | null
    probeImageBase64?: string | null
    probeDpi?: number
    probeAugmentation?: AugmentationConfig | null
    candidateSampleId?: number | null
    candidateImageBase64?: string | null
    candidateDpi?: number
    threshold?: number
    saveExperiment?: boolean
    experimentName?: string | null
  }) =>
    request<CompareResponse>('/api/lab/compare', {
      method: 'POST',
      body: JSON.stringify(payload)
    }),

  identifyOneToMany: (payload: {
    probeSampleId?: number | null
    probeImageBase64?: string | null
    probeDpi?: number
    probeAugmentation?: AugmentationConfig | null
    datasetId?: number | null
    includeAugmented?: boolean
    excludeSelf?: boolean
    threshold?: number
    topK?: number
    saveExperiment?: boolean
    experimentName?: string | null
  }) =>
    request<IdentifyResponse>('/api/lab/identify', {
      method: 'POST',
      body: JSON.stringify(payload)
    }),

  runAugmentationSweep: (payload: {
    sampleId: number
    presetCodes?: string[] | null
    threshold?: number
    saveVariants?: boolean
    experimentName?: string | null
  }) =>
    request<AugmentationSweepResponse>('/api/lab/experiments/augmentation-sweep', {
      method: 'POST',
      body: JSON.stringify(payload)
    }),

  runDatasetBenchmark: (payload: {
    datasetId: number
    includeAugmented?: boolean
    threshold?: number
    maxImpostorPairs?: number
    experimentName?: string | null
  }) =>
    request<DatasetBenchmarkResponse>('/api/lab/experiments/benchmark', {
      method: 'POST',
      body: JSON.stringify(payload)
    }),

  listExperiments: () => request<ExperimentSummaryDto[]>('/api/lab/experiments'),

  getExperiment: (id: number) => request<ExperimentDetailDto>(`/api/lab/experiments/${id}`),

  deleteExperiment: (id: number) =>
    request<void>(`/api/lab/experiments/${id}`, { method: 'DELETE' }),

  getCicdMetadata: () => request<CicdMetadataDto>('/api/lab/cicd/metadata'),

  listCicdRuns: () => request<CicdRunDto[]>('/api/lab/cicd/runs'),

  triggerCicdRun: (payload: {
    pipelineType?: string
    triggerEvent?: string
    branchOrTag?: string
    commitMessage?: string
    scenario?: string
    triggeredBy?: string
  }) =>
    request<CicdRunDto>('/api/lab/cicd/trigger', {
      method: 'POST',
      body: JSON.stringify(payload)
    }),

  deleteCicdRun: (id: number) =>
    request<void>(`/api/lab/cicd/runs/${id}`, { method: 'DELETE' }),

  clearCicdRuns: () =>
    request<void>('/api/lab/cicd/runs', { method: 'DELETE' }),

  searchLegacyUser: (fingerprintBase64: string) =>
    request<{
      id: number
      name: string
      surname: string
      email: string
      nroDocument: string
      phoneNumber: string
      matchScore: number
      roleName: string | null
      roleId: number | null
    }>('/api/huella/buscar', {
      method: 'POST',
      body: JSON.stringify({ fingerprint: fingerprintBase64 })
    })
}

export function formatBytes(bytes: number): string {
  if (!bytes || bytes <= 0) return '0 B'
  const units = ['B', 'KB', 'MB', 'GB']
  let val = bytes
  let idx = 0
  while (val >= 1024 && idx < units.length - 1) {
    val /= 1024
    idx++
  }
  return `${val >= 10 || idx === 0 ? val.toFixed(0) : val.toFixed(1)} ${units[idx]}`
}

export function fileToBase64(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => resolve(String(reader.result || ''))
    reader.onerror = () => reject(new Error('No se pudo leer el archivo seleccionado'))
    reader.readAsDataURL(file)
  })
}
