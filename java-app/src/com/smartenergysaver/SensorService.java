package com.smartenergysaver;

import java.util.Random;

public class SensorService {
    private final Random random = new Random();

    public double simulatePower(boolean occupancy, boolean applianceState) {
        if (!applianceState) {
            return 3 + random.nextDouble() * 4;
        }
        if (occupancy) {
            return 50 + random.nextDouble() * 30;
        }
        return 40 + random.nextDouble() * 25;
    }
}
