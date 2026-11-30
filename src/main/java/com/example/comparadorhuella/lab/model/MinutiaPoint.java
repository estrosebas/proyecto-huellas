package com.example.comparadorhuella.lab.model;

public record MinutiaPoint(
    int index,
    int x,
    int y,
    double directionRad,
    double directionDeg,
    String type
) {}
