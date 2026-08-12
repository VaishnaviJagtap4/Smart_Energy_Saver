package com.smartenergysaver;

import java.util.Random;

public class OccupancyService {
    private final Random random = new Random();
    private int tick = 0;

    public boolean detectOccupancy() {
        tick++;
        if (tick % 3 == 0) {
            return true;
        }
        return random.nextDouble() < 0.4;
    }
}
