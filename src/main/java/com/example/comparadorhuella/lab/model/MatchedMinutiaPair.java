package com.example.comparadorhuella.lab.model;

public record MatchedMinutiaPair(
    int probeIndex,
    int candidateIndex,
    boolean root
) {}
