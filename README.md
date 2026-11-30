# FingerLab

Mini laboratorio biométrico de huellas dactilares construido sobre **SourceAFIS 3.18.1**, **Spring Boot 3.5**, **SQLite embebido** y **Vue 3 + PrimeVue 4**, empaquetado en un único JAR ejecutable.

## Características

- **Base de datos SQLite embebida:** Persistencia local sin servidores externos (`./data/fingerlab.db`, modo WAL), lista al instante al ejecutar el JAR.
- **Catálogo de datasets públicos gratuitos:**
  - **Starter Pack offline (incluido en el JAR):** Huellas reales de referencia Apache-2.0 (`robertvazan/sourceafis-java`) sembradas automáticamente en el primer arranque junto a 2 variantes aumentadas de ejemplo.
  - **Descarga directa FVC2000 / FVC2002 / FVC2004 (Set B):** 10 datasets gratuitos de BioLab (Univ. de Bologna) con parsing automático `sujeto_impresion.tif`, conversión a PNG y extracción de templates SourceAFIS al DPI oficial de cada sensor.
  - **Importación manual:** Carga de imágenes individuales (`PNG`, `JPG`, `BMP`, `TIF`) o archivos `.zip`.
- **Inspección de templates y minucias (SourceAFIS Transparency):**
  - Deserialización CBOR de templates (`version`, tamaño en bytes, memoria RAM, tiempos de extracción).
  - Visualizador interactivo de terminaciones (`ENDING`) y bifurcaciones (`BIFURCATION`) con vectores de orientación, retícula de coordenadas y capas internas de SourceAFIS (`equalized-image`, `binarized-image`, `filtered-binary-image`, `inner-mask`).
  - Re-extracción de templates a cualquier DPI para probar sensibilidad métrica.
- **Laboratorio de augmentación:**
  - Rotaciones libres (`-180°` a `+180°` y presets `90°`, `180°`, `270°`), espejo horizontal (`flipH`), espejo vertical (`flipV`), inversión tonal / negativo (`255 - I`), brillo, contraste, desenfoque gaussiano, ruido aditivo, simulación biométrica de dedo seco/húmedo (morfología), recorte parcial, oclusión/cicatriz y escalado (desajuste DPI).
  - Evaluación en vivo contra la huella original, guardado de variantes aumentadas en SQLite listas para pruebas 1:1 / 1:N, y **Stress Sweep** automático de los 17 presets.
- **Comparador 1:1 y Búsqueda 1:N:**
  - Grafo visual dual de emparejamiento SourceAFIS (`root`, árbol de aristas y aristas de soporte) + desglose completo de `ScoringData`.
  - Identificación 1:N sobre templates CBOR pre-extraídos en SQLite + consola integrada para el endpoint original `POST /api/huella/buscar`.
- **Benchmarks biométricos:** Evaluación de pares genuinos vs impostores con histograma de distribución, curva FAR / FRR y estimación de EER.

- **Interfaz Dark-First (Vue 3 + PrimeVue 4):** Tema oscuro tipo laboratorio biométrico activo por defecto (con botón para alternar a tema claro), gráficos SVG, retícula de coordenadas y cero dependencias externas al empaquetarse dentro del JAR.
- **Simulador CI/CD interactivo (`/cicd`):** Consola mock persistida en SQLite pensada para evaluación docente, que permite disparar en vivo 4 escenarios (*Green Build*, *Release CD Tag*, *Fallo en test biométrico* y *Fallo TypeScript*), ver los logs de las 6 etapas (con sonda biométrica real SourceAFIS), descargar el reporte JSON e inspeccionar los workflows reales `.github/workflows/ci.yml` y `release.yml`.
- **Presentación ejecutiva:** Deck de 12 diapositivas en tema oscuro listo para exponer en [docs/FingerLab-Presentacion.pptx](docs/FingerLab-Presentacion.pptx).

## Requisitos

- **Ejecutar el JAR compilado:** Solo **Java 21**.
- **Compilar desde código fuente:** **Java 21** y **Node.js 22** (para construir el frontend Vue + PrimeVue).

## Compilar y ejecutar todo en un solo JAR

```powershell
# Compila frontend (Vue + PrimeVue), ejecuta tests en SQLite y genera el fat JAR único
.\gradlew.bat clean check bootJar

# Levanta toda la aplicación (API + UI Vue) en http://localhost:8086
java -jar build\libs\fingerlab-0.1.0.jar
```

En Linux / macOS:

```bash
./gradlew clean check bootJar
java -jar build/libs/fingerlab-0.1.0.jar
```

### Desarrollo (Hot Reload)

```powershell
# Terminal 1: backend Spring Boot con SQLite (sin recompilar frontend)
.\gradlew.bat bootRun -PskipFrontend=true

# Terminal 2: frontend Vue 3 + PrimeVue con proxy a :8086
cd frontend
npm install
npm run dev
```

## Configuración por variables de entorno

| Variable | Por defecto | Descripción |
| --- | --- | --- |
| `SERVER_PORT` | `8086` | Puerto HTTP de Spring Boot |
| `FINGERLAB_DB_PATH` | `./data/fingerlab.db` | Ruta al archivo SQLite embebido |
| `FINGERLAB_SEED_STARTER` | `true` | Siembra automáticamente el Starter Pack si la BD está vacía |
| `APP_LOG_LEVEL` | `INFO` | Nivel de logs del paquete de la aplicación |

## API REST principal

- `GET /api/lab/health` — Estado del servicio
- `GET /api/lab/overview` — Telemetría del laboratorio y SQLite
- `GET /api/lab/catalog` — Catálogo de datasets gratuitos
- `POST /api/lab/catalog/{code}/import?maxSamples=40` — Descarga/importa un dataset del catálogo
- `GET /api/lab/datasets` · `POST /api/lab/datasets/upload` · `DELETE /api/lab/datasets/{id}`
- `GET /api/lab/samples` · `GET /api/lab/samples/{id}` · `GET /api/lab/samples/{id}/image` · `GET /api/lab/samples/{id}/layers` · `POST /api/lab/samples/{id}/reextract`
- `GET /api/lab/augment/presets` · `POST /api/lab/augment/preview` · `POST /api/lab/augment/save`
- `POST /api/lab/compare` — Verificación 1:1 con transparencia SourceAFIS
- `POST /api/lab/identify` — Búsqueda 1:N contra SQLite
- `POST /api/lab/experiments/augmentation-sweep` — Barrido automático de augmentaciones
- `POST /api/lab/experiments/benchmark` — Benchmark FAR / FRR / EER por dataset
- `GET /api/lab/experiments` · `GET /api/lab/experiments/{id}` · `DELETE /api/lab/experiments/{id}`
- `GET /api/lab/cicd/metadata` · `GET /api/lab/cicd/runs` · `POST /api/lab/cicd/trigger` · `DELETE /api/lab/cicd/runs/{id}` — Simulador CI/CD (Mock interactivo)
- `POST /api/huella/buscar` — Endpoint original compatible con búsqueda de usuarios en `family_and_friends`

## CI/CD (GitHub Actions)

- **CI (`.github/workflows/ci.yml`):** En cada `push` o `pull_request` a `main`, valida TypeScript y compila el frontend Vue/PrimeVue, corre todas las pruebas unitarias e integración con SQLite, genera el fat JAR único, ejecuta un **smoke test real levantando `java -jar`** y publica el JAR como artefacto.
- **Release CD (`.github/workflows/release.yml`):** Al crear un tag `v*` (o mediante ejecución manual), construye y publica un GitHub Release con `fingerlab.jar` y su checksum `fingerlab.jar.sha256`.
