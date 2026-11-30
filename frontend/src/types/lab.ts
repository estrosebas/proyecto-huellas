export interface MinutiaPoint {
  index: number
  x: number
  y: number
  directionRad: number
  directionDeg: number
  type: 'ENDING' | 'BIFURCATION'
}

export interface MatchedMinutiaPair {
  probeIndex: number
  candidateIndex: number
  root: boolean
}

export interface MatchedEdgePair {
  probeFrom: number
  probeTo: number
  candidateFrom: number
  candidateTo: number
  support: boolean
}

export interface ScoreBreakdown {
  minutiaCount: number
  minutiaScore: number
  minutiaFractionInProbe: number
  minutiaFractionInCandidate: number
  minutiaFraction: number
  minutiaFractionScore: number
  supportingEdgeSum: number
  edgeCount: number
  edgeScore: number
  supportedMinutiaCount: number
  supportedMinutiaScore: number
  minutiaTypeHits: number
  minutiaTypeScore: number
  distanceErrorSum: number
  distanceAccuracySum: number
  distanceAccuracyScore: number
  angleAccuracyScore: number
  totalScore: number
  shapedScore: number
}

export interface DetailedMatchResult {
  score: number
  matched: boolean
  threshold: number
  durationMs: number
  matchedMinutiaeCount: number
  rootPair: MatchedMinutiaPair | null
  pairs: MatchedMinutiaPair[]
  treeEdges: MatchedEdgePair[]
  supportEdges: MatchedEdgePair[]
  breakdown: ScoreBreakdown
}

export interface AugmentationConfig {
  rotationDegrees: number
  flipHorizontal: boolean
  flipVertical: boolean
  invertTone: boolean
  brightnessDelta: number
  contrastFactor: number
  blurRadius: number
  noiseSigma: number
  ridgeMorphology: number
  cropPercent: number
  occlusionPercent: number
  scaleFactor: number
  noiseSeed: number
  preserveCanvasSize: boolean
}

export const defaultAugmentationConfig = (): AugmentationConfig => ({
  rotationDegrees: 0,
  flipHorizontal: false,
  flipVertical: false,
  invertTone: false,
  brightnessDelta: 0,
  contrastFactor: 1.0,
  blurRadius: 0,
  noiseSigma: 0,
  ridgeMorphology: 0,
  cropPercent: 0,
  occlusionPercent: 0,
  scaleFactor: 1.0,
  noiseSeed: 42,
  preserveCanvasSize: true
})

export interface AugmentationPreset {
  code: string
  name: string
  category: string
  description: string
  config: AugmentationConfig
}

export interface CatalogDatasetItem {
  code: string
  name: string
  description: string
  sourceType: string
  downloadUrl: string
  sensorType: string
  resolutionHint: string
  defaultDpi: number
  expectedSamples: number
  licenseInfo: string
  installed: boolean
  installedDatasetId: number | null
  installedSampleCount: number
  installedAugmentedCount: number
}

export interface DatasetDto {
  id: number
  code: string
  name: string
  description: string
  sourceType: string
  sourceUrl: string | null
  sensorType: string | null
  licenseInfo: string | null
  defaultDpi: number
  originalCount: number
  augmentedCount: number
  totalCount: number
  createdAt: string
}

export interface DatasetImportResult {
  dataset: DatasetDto
  importedCount: number
  skippedDuplicates: number
  failedCount: number
  durationMs: number
  warnings: string[]
}

export interface SampleSummaryDto {
  id: number
  datasetId: number
  datasetCode: string
  datasetName: string
  subjectCode: string
  impressionCode: string
  label: string
  fileName: string
  originalFormat: string
  width: number
  height: number
  templateWidth: number
  templateHeight: number
  dpi: number
  templateVersion: string
  templateMemoryBytes: number
  minutiaCount: number
  endingCount: number
  bifurcationCount: number
  extractionTimeMs: number
  augmented: boolean
  parentSampleId: number | null
  augmentationSummary: string | null
  sha256: string
  imageUrl: string
  createdAt: string
}

export interface SampleDetailDto {
  summary: SampleSummaryDto
  templateByteSize: number
  templateHexPreview: string
  minutiae: MinutiaPoint[]
  augmentationConfig: AugmentationConfig | null
  augmentedVariants: SampleSummaryDto[]
}

export interface DiagnosticLayersResult {
  width: number
  height: number
  layers: Record<string, string>
}

export interface SpecimenMetrics {
  imageWidth: number
  imageHeight: number
  templateWidth: number
  templateHeight: number
  dpi: number
  templateByteSize: number
  templateMemoryBytes: number
  minutiaCount: number
  endingCount: number
  bifurcationCount: number
  extractionTimeMs: number
  minutiae: MinutiaPoint[]
}

export interface AugmentationPreviewResponse {
  sourceSampleId: number | null
  sourceLabel: string
  originalImageDataUrl: string
  augmentedImageDataUrl: string
  appliedConfig: AugmentationConfig
  summary: string
  originalMetrics: SpecimenMetrics
  augmentedMetrics: SpecimenMetrics
  matchAgainstOriginal: DetailedMatchResult
}

export interface SaveAugmentationResponse {
  savedSample: SampleDetailDto
  matchAgainstOriginal: DetailedMatchResult
}

export interface CompareSpecimen {
  sampleId: number | null
  label: string
  subjectCode: string | null
  datasetCode: string
  augmented: boolean
  augmentationSummary: string | null
  imageWidth: number
  imageHeight: number
  templateWidth: number
  templateHeight: number
  dpi: number
  minutiaCount: number
  endingCount: number
  bifurcationCount: number
  imageUrlOrDataUrl: string
  minutiae: MinutiaPoint[]
}

export interface CompareResponse {
  experimentId: number | null
  probe: CompareSpecimen
  candidate: CompareSpecimen
  sameSubject: boolean
  match: DetailedMatchResult
}

export interface IdentifyHit {
  rank: number
  sampleId: number
  datasetId: number
  datasetCode: string
  subjectCode: string
  impressionCode: string
  label: string
  augmented: boolean
  parentSampleId: number | null
  augmentationSummary: string | null
  minutiaCount: number
  score: number
  matched: boolean
  sameSubject: boolean
  imageUrl: string
}

export interface IdentifyResponse {
  experimentId: number | null
  probe: CompareSpecimen
  threshold: number
  totalCandidatesEvaluated: number
  matchedCount: number
  durationMs: number
  comparisonsPerSecond: number
  hits: IdentifyHit[]
}

export interface SweepItemResult {
  presetCode: string
  presetName: string
  category: string
  summary: string
  config: AugmentationConfig
  score: number
  matched: boolean
  minutiaCount: number
  matchedMinutiaeCount: number
  minutiaeRetentionPct: number
  durationMs: number
  savedVariantId: number | null
  thumbnailDataUrl: string
}

export interface AugmentationSweepResponse {
  experimentId: number
  sourceSampleId: number
  sourceLabel: string
  sourceMinutiaCount: number
  threshold: number
  totalPresets: number
  passedCount: number
  passRatePct: number
  averageScore: number
  totalDurationMs: number
  items: SweepItemResult[]
}

export interface ThresholdPoint {
  threshold: number
  farPct: number
  frrPct: number
  tarPct: number
}

export interface HistogramBin {
  rangeLabel: string
  minScore: number
  maxScore: number
  genuineCount: number
  impostorCount: number
}

export interface BenchmarkPairSample {
  probeSampleId: number
  probeLabel: string
  candidateSampleId: number
  candidateLabel: string
  sameSubject: boolean
  score: number
  matched: boolean
}

export interface DatasetBenchmarkResponse {
  experimentId: number
  datasetId: number
  datasetName: string
  threshold: number
  sampleCount: number
  subjectCount: number
  genuinePairCount: number
  impostorPairCount: number
  genuineMean: number
  genuineMin: number
  genuineMax: number
  impostorMean: number
  impostorMax: number
  farPct: number
  frrPct: number
  tarPct: number
  accuracyPct: number
  eerPct: number
  eerThreshold: number
  durationMs: number
  thresholdCurve: ThresholdPoint[]
  histogram: HistogramBin[]
  notablePairs: BenchmarkPairSample[]
}

export interface ExperimentSummaryDto {
  id: number
  name: string
  experimentType: 'VERIFY_1_TO_1' | 'IDENTIFY_1_TO_N' | 'AUGMENTATION_SWEEP' | 'DATASET_BENCHMARK'
  threshold: number
  probeSampleId: number | null
  candidateSampleId: number | null
  datasetId: number | null
  totalComparisons: number
  matchedCount: number
  bestScore: number
  durationMs: number
  summaryJson: string | null
  createdAt: string
}

export interface ExperimentItemDto {
  id: number
  probeSampleId: number | null
  probeLabel: string | null
  candidateSampleId: number | null
  candidateLabel: string | null
  sameSubject: boolean
  transformLabel: string | null
  score: number
  matched: boolean
  matchedMinutiaeCount: number
  minutiaCount: number
  durationMs: number
}

export interface ExperimentDetailDto {
  summary: ExperimentSummaryDto
  configJson: string | null
  items: ExperimentItemDto[]
}

export interface LabOverviewDto {
  appName: string
  sourceAfisVersion: string
  databaseEngine: string
  databasePath: string
  databaseSizeBytes: number
  totalDatasets: number
  totalSamples: number
  originalSamples: number
  augmentedSamples: number
  totalExperiments: number
  averageMinutiaCount: number
  totalTemplateMemoryBytes: number
  defaultThreshold: number
  defaultDpi: number
  datasets: DatasetDto[]
  recentExperiments: ExperimentSummaryDto[]
}

export interface CicdStageDto {
  order: number
  key: string
  name: string
  job: string
  status: 'PASSED' | 'FAILED' | 'SKIPPED' | 'RUNNING' | 'PENDING'
  durationMs: number
  summary: string
  logs: string[]
}

export interface CicdRunDto {
  id: number
  runNumber: number
  pipelineType: 'CI' | 'RELEASE_CD' | string
  triggerEvent: string
  branchOrTag: string
  commitSha: string
  commitMessage: string
  scenario: string
  status: 'PASSED' | 'FAILED'
  durationMs: number
  artifactName: string | null
  artifactSha256: string | null
  triggeredBy: string
  mockMode: boolean
  stages: CicdStageDto[]
  createdAt: string
}

export interface WorkflowDefinitionDto {
  fileName: string
  title: string
  triggerSummary: string
  yamlContent: string
}

export interface CicdScenarioDto {
  code: string
  name: string
  description: string
  expectedOutcome: string
}

export interface CicdMetadataDto {
  mockMode: boolean
  disclaimer: string
  scenarios: CicdScenarioDto[]
  workflows: WorkflowDefinitionDto[]
}
