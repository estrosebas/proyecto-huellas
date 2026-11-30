package com.example.comparadorhuella.lab.model;

import java.util.List;

public record DetailedMatchResult(
    double score,
    boolean matched,
    double threshold,
    long durationMs,
    int matchedMinutiaeCount,
    MatchedMinutiaPair rootPair,
    List<MatchedMinutiaPair> pairs,
    List<MatchedEdgePair> treeEdges,
    List<MatchedEdgePair> supportEdges,
    ScoreBreakdown breakdown
) {}
