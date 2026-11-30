package com.example.comparadorhuella.lab.model;

public record MatchedEdgePair(
    int probeFrom,
    int probeTo,
    int candidateFrom,
    int candidateTo,
    boolean support
) {}
