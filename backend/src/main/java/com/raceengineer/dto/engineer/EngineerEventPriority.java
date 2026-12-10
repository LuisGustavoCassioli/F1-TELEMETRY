package com.raceengineer.dto.engineer;

public enum EngineerEventPriority {
    CRITICAL(4),
    HIGH(3),
    MEDIUM(2),
    LOW(1);

    private final int weight;

    EngineerEventPriority(int weight) {
        this.weight = weight;
    }

    public int getWeight() {
        return weight;
    }
}
