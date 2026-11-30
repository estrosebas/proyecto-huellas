package com.example.comparadorhuella.lab.service;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.example.comparadorhuella.lab.model.DetailedMatchResult;
import com.example.comparadorhuella.lab.model.DiagnosticLayersResult;
import com.example.comparadorhuella.lab.model.MatchedEdgePair;
import com.example.comparadorhuella.lab.model.MatchedMinutiaPair;
import com.example.comparadorhuella.lab.model.MinutiaPoint;
import com.example.comparadorhuella.lab.model.ScoreBreakdown;
import com.example.comparadorhuella.lab.model.TemplateInspection;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.cbor.CBORFactory;
import com.machinezoo.sourceafis.FingerprintImage;
import com.machinezoo.sourceafis.FingerprintImageOptions;
import com.machinezoo.sourceafis.FingerprintMatcher;
import com.machinezoo.sourceafis.FingerprintTemplate;
import com.machinezoo.sourceafis.FingerprintTransparency;

@Service
public class SourceAfisEngineService {

    private static final double DEFAULT_DPI = 500.0;
    private final ObjectMapper cborMapper;

    public SourceAfisEngineService() {
        this.cborMapper = new ObjectMapper(new CBORFactory());
    }

    public TemplateInspection extract(byte[] rawImageBytes, double dpi) {
        double effectiveDpi = sanitizeDpi(dpi);
        ImageCodecUtils.NormalizedImage normalized = ImageCodecUtils.normalizeToPng(rawImageBytes);

        long startNanos = System.nanoTime();
        FingerprintImage fpImage = new FingerprintImage(
            normalized.pngBytes(),
            new FingerprintImageOptions().dpi(effectiveDpi)
        );
        FingerprintTemplate template = new FingerprintTemplate(fpImage);
        long elapsedMs = Math.max(1L, (System.nanoTime() - startNanos) / 1_000_000L);

        byte[] templateBytes = template.toByteArray();
        ParsedTemplate parsed = parsePersistentTemplate(templateBytes, normalized.width(), normalized.height());

        return new TemplateInspection(
            parsed.version(),
            parsed.width(),
            parsed.height(),
            normalized.width(),
            normalized.height(),
            effectiveDpi,
            templateBytes.length,
            template.memory(),
            parsed.minutiae().size(),
            parsed.endingCount(),
            parsed.bifurcationCount(),
            elapsedMs,
            parsed.minutiae(),
            templateBytes,
            normalized.pngBytes(),
            normalized.sha256()
        );
    }

    public FingerprintTemplate deserializeTemplate(byte[] templateBytes) {
        return new FingerprintTemplate(templateBytes);
    }

    public List<MinutiaPoint> parseMinutiaeFromTemplateBytes(byte[] templateBytes) {
        return parsePersistentTemplate(templateBytes, 0, 0).minutiae();
    }

    public double matchFast(FingerprintMatcher matcher, FingerprintTemplate candidate) {
        return matcher.match(candidate);
    }

    public DetailedMatchResult compareDetailed(
            byte[] probeTemplateBytes,
            byte[] candidateTemplateBytes,
            double threshold) {
        FingerprintTemplate probe = deserializeTemplate(probeTemplateBytes);
        FingerprintTemplate candidate = deserializeTemplate(candidateTemplateBytes);
        return compareDetailed(probe, candidate, threshold);
    }

    public DetailedMatchResult compareDetailed(
            FingerprintTemplate probe,
            FingerprintTemplate candidate,
            double threshold) {
        MatchTransparencyCollector collector = new MatchTransparencyCollector();
        long startNanos = System.nanoTime();
        double score;
        try (FingerprintTransparency ignored = collector) {
            FingerprintMatcher matcher = new FingerprintMatcher(probe);
            score = matcher.match(candidate);
        }
        long elapsedMs = Math.max(1L, (System.nanoTime() - startNanos) / 1_000_000L);

        PairingPayload pairing = parsePairing(collector.bestPairingCbor);
        ScoreBreakdown breakdown = parseScoreBreakdown(collector.bestScoreCbor);

        return new DetailedMatchResult(
            round2(score),
            score >= threshold,
            threshold,
            elapsedMs,
            pairing.pairs().size(),
            pairing.root(),
            pairing.pairs(),
            pairing.treeEdges(),
            pairing.supportEdges(),
            breakdown
        );
    }

    public DiagnosticLayersResult extractDiagnosticLayers(byte[] pngBytes, double dpi) {
        double effectiveDpi = sanitizeDpi(dpi);
        DiagnosticCollector collector = new DiagnosticCollector();

        try (FingerprintTransparency ignored = collector) {
            FingerprintImage fpImage = new FingerprintImage(
                pngBytes,
                new FingerprintImageOptions().dpi(effectiveDpi)
            );
            new FingerprintTemplate(fpImage);
        }

        Map<String, String> layers = new LinkedHashMap<>();
        int width = 0;
        int height = 0;

        for (Map.Entry<String, byte[]> entry : collector.captured.entrySet()) {
            RenderedLayer rendered = renderCborMatrixLayer(entry.getKey(), entry.getValue());
            if (rendered != null) {
                layers.put(entry.getKey(), ImageCodecUtils.toPngDataUrl(rendered.pngBytes()));
                if (width == 0) {
                    width = rendered.width();
                    height = rendered.height();
                }
            }
        }

        return new DiagnosticLayersResult(width, height, layers);
    }

    private ParsedTemplate parsePersistentTemplate(byte[] templateBytes, int fallbackW, int fallbackH) {
        try {
            JsonNode root = cborMapper.readTree(templateBytes);
            String version = root.path("version").asText("3.18.1");
            int width = root.path("width").asInt(fallbackW);
            int height = root.path("height").asInt(fallbackH);
            JsonNode posX = root.path("positionsX");
            JsonNode posY = root.path("positionsY");
            JsonNode dirs = root.path("directions");
            String types = root.path("types").asText("");

            int count = Math.min(posX.size(), posY.size());
            List<MinutiaPoint> minutiae = new ArrayList<>(count);
            int endings = 0;
            int bifurcations = 0;

            for (int i = 0; i < count; i++) {
                int x = posX.get(i).asInt();
                int y = posY.get(i).asInt();
                double rad = i < dirs.size() ? dirs.get(i).asDouble() : 0.0;
                double deg = Math.toDegrees(rad);
                char typeCode = i < types.length() ? types.charAt(i) : 'E';
                String type;
                if (typeCode == 'B' || typeCode == 'b') {
                    type = "BIFURCATION";
                    bifurcations++;
                } else {
                    type = "ENDING";
                    endings++;
                }
                minutiae.add(new MinutiaPoint(i, x, y, round4(rad), round2(deg), type));
            }
            return new ParsedTemplate(version, width, height, minutiae, endings, bifurcations);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo inspeccionar el template CBOR de SourceAFIS", e);
        }
    }

    private PairingPayload parsePairing(byte[] cbor) {
        if (cbor == null || cbor.length == 0) {
            return new PairingPayload(null, List.of(), List.of(), List.of());
        }
        try {
            JsonNode node = cborMapper.readTree(cbor);
            MatchedMinutiaPair rootPair = null;
            JsonNode rootNode = node.get("root");
            Set<String> seenPairs = new LinkedHashSet<>();
            List<MatchedMinutiaPair> pairs = new ArrayList<>();

            if (rootNode != null && rootNode.isObject() && rootNode.has("probe") && rootNode.has("candidate")) {
                int p = rootNode.get("probe").asInt();
                int c = rootNode.get("candidate").asInt();
                rootPair = new MatchedMinutiaPair(p, c, true);
                seenPairs.add(p + ":" + c);
                pairs.add(rootPair);
            }

            List<MatchedEdgePair> treeEdges = new ArrayList<>();
            JsonNode treeNode = node.get("tree");
            if (treeNode != null && treeNode.isArray()) {
                for (JsonNode edge : treeNode) {
                    int pf = edge.path("probeFrom").asInt();
                    int pt = edge.path("probeTo").asInt();
                    int cf = edge.path("candidateFrom").asInt();
                    int ct = edge.path("candidateTo").asInt();
                    treeEdges.add(new MatchedEdgePair(pf, pt, cf, ct, false));
                    if (seenPairs.add(pf + ":" + cf)) {
                        pairs.add(new MatchedMinutiaPair(pf, cf, false));
                    }
                    if (seenPairs.add(pt + ":" + ct)) {
                        pairs.add(new MatchedMinutiaPair(pt, ct, false));
                    }
                }
            }

            List<MatchedEdgePair> supportEdges = new ArrayList<>();
            JsonNode supportNode = node.get("support");
            if (supportNode != null && supportNode.isArray()) {
                for (JsonNode edge : supportNode) {
                    int pf = edge.path("probeFrom").asInt();
                    int pt = edge.path("probeTo").asInt();
                    int cf = edge.path("candidateFrom").asInt();
                    int ct = edge.path("candidateTo").asInt();
                    supportEdges.add(new MatchedEdgePair(pf, pt, cf, ct, true));
                }
            }

            return new PairingPayload(rootPair, pairs, treeEdges, supportEdges);
        } catch (IOException e) {
            return new PairingPayload(null, List.of(), List.of(), List.of());
        }
    }

    private ScoreBreakdown parseScoreBreakdown(byte[] cbor) {
        if (cbor == null || cbor.length == 0) {
            return ScoreBreakdown.empty();
        }
        try {
            JsonNode n = cborMapper.readTree(cbor);
            return new ScoreBreakdown(
                n.path("minutiaCount").asInt(0),
                round2(n.path("minutiaScore").asDouble(0)),
                round4(n.path("minutiaFractionInProbe").asDouble(0)),
                round4(n.path("minutiaFractionInCandidate").asDouble(0)),
                round4(n.path("minutiaFraction").asDouble(0)),
                round2(n.path("minutiaFractionScore").asDouble(0)),
                n.path("supportingEdgeSum").asInt(0),
                n.path("edgeCount").asInt(0),
                round2(n.path("edgeScore").asDouble(0)),
                n.path("supportedMinutiaCount").asInt(0),
                round2(n.path("supportedMinutiaScore").asDouble(0)),
                n.path("minutiaTypeHits").asInt(0),
                round2(n.path("minutiaTypeScore").asDouble(0)),
                n.path("distanceErrorSum").asInt(0),
                n.path("distanceAccuracySum").asInt(0),
                round2(n.path("distanceAccuracyScore").asDouble(0)),
                round2(n.path("angleAccuracyScore").asDouble(0)),
                round2(n.path("totalScore").asDouble(0)),
                round2(n.path("shapedScore").asDouble(0))
            );
        } catch (IOException e) {
            return ScoreBreakdown.empty();
        }
    }

    private RenderedLayer renderCborMatrixLayer(String key, byte[] cbor) {
        try {
            JsonNode node = cborMapper.readTree(cbor);
            int width = node.path("width").asInt(0);
            int height = node.path("height").asInt(0);
            JsonNode cells = node.get("cells");
            if (width <= 0 || height <= 0 || cells == null || !cells.isArray() || cells.size() < width * height) {
                return null;
            }

            BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
            boolean isBoolean = cells.get(0).isBoolean();

            if (isBoolean) {
                boolean invertForRidges = key.contains("binary") || key.contains("binarized");
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        boolean val = cells.get(y * width + x).asBoolean();
                        int gray = invertForRidges ? (val ? 25 : 242) : (val ? 235 : 30);
                        int rgb = (gray << 16) | (gray << 8) | gray;
                        img.setRGB(x, y, rgb);
                    }
                }
            } else {
                double min = Double.POSITIVE_INFINITY;
                double max = Double.NEGATIVE_INFINITY;
                int total = width * height;
                for (int i = 0; i < total; i++) {
                    double v = cells.get(i).asDouble();
                    if (Double.isFinite(v)) {
                        if (v < min) min = v;
                        if (v > max) max = v;
                    }
                }
                double span = (max - min) > 1e-9 ? (max - min) : 1.0;
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        double v = cells.get(y * width + x).asDouble();
                        double norm = Double.isFinite(v) ? (v - min) / span : 0.5;
                        int gray = (int) Math.round(Math.max(0.0, Math.min(1.0, norm)) * 255.0);
                        int rgb = (gray << 16) | (gray << 8) | gray;
                        img.setRGB(x, y, rgb);
                    }
                }
            }

            return new RenderedLayer(width, height, ImageCodecUtils.encodePng(img));
        } catch (IOException e) {
            return null;
        }
    }

    private double sanitizeDpi(double dpi) {
        if (!Double.isFinite(dpi) || dpi < 100.0 || dpi > 2000.0) {
            return DEFAULT_DPI;
        }
        return dpi;
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private static double round4(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }

    private record ParsedTemplate(
        String version,
        int width,
        int height,
        List<MinutiaPoint> minutiae,
        int endingCount,
        int bifurcationCount
    ) {}

    private record PairingPayload(
        MatchedMinutiaPair root,
        List<MatchedMinutiaPair> pairs,
        List<MatchedEdgePair> treeEdges,
        List<MatchedEdgePair> supportEdges
    ) {}

    private record RenderedLayer(int width, int height, byte[] pngBytes) {}

    private static final class MatchTransparencyCollector extends FingerprintTransparency {
        byte[] bestPairingCbor;
        byte[] bestScoreCbor;

        @Override
        public boolean accepts(String key) {
            return "best-pairing".equals(key) || "best-score".equals(key);
        }

        @Override
        public void take(String key, String mime, byte[] data) {
            if ("best-pairing".equals(key)) {
                this.bestPairingCbor = data;
            } else if ("best-score".equals(key)) {
                this.bestScoreCbor = data;
            }
        }
    }

    private static final class DiagnosticCollector extends FingerprintTransparency {
        private static final Set<String> KEYS = Set.of(
            "equalized-image",
            "binarized-image",
            "filtered-binary-image",
            "inner-mask"
        );
        final Map<String, byte[]> captured = new LinkedHashMap<>();

        @Override
        public boolean accepts(String key) {
            return KEYS.contains(key);
        }

        @Override
        public void take(String key, String mime, byte[] data) {
            captured.put(key, data);
        }
    }
}
