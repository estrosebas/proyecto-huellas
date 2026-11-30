package com.example.comparadorhuella.lab.model;

public record ScoreBreakdown(
    int minutiaCount,
    double minutiaScore,
    double minutiaFractionInProbe,
    double minutiaFractionInCandidate,
    double minutiaFraction,
    double minutiaFractionScore,
    int supportingEdgeSum,
    int edgeCount,
    double edgeScore,
    int supportedMinutiaCount,
    double supportedMinutiaScore,
    int minutiaTypeHits,
    double minutiaTypeScore,
    int distanceErrorSum,
    int distanceAccuracySum,
    double distanceAccuracyScore,
    double angleAccuracyScore,
    double totalScore,
    double shapedScore
) {
    public static ScoreBreakdown empty() {
        return new ScoreBreakdown(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }
}
