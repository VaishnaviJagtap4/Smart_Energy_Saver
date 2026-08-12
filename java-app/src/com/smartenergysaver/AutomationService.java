package com.smartenergysaver;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class AutomationService {
    private final AppState appState;
    private final OccupancyService occupancyService;
    private final SensorService sensorService;
    private final StorageService storageService;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    public AutomationService(AppState appState, OccupancyService occupancyService, SensorService sensorService, StorageService storageService) {
        this.appState = appState;
        this.occupancyService = occupancyService;
        this.sensorService = sensorService;
        this.storageService = storageService;
    }

    public void start() {
        scheduler.scheduleAtFixedRate(this::runCycle, 0, 15, TimeUnit.SECONDS);
    }

    public void stop() {
        scheduler.shutdownNow();
    }

    private void runCycle() {
        boolean occupancy = occupancyService.detectOccupancy();
        boolean desiredState = occupancy;
        double measuredPower = sensorService.simulatePower(occupancy, desiredState);
        storageService.appendEnergyLog(occupancy, desiredState, measuredPower);
        appState.setOccupancy(occupancy);

        if (desiredState != appState.isApplianceState()) {
            appState.setApplianceState(desiredState);
            String eventType = desiredState ? "auto_on" : "auto_off";
            String description = desiredState ? "occupancy_detected" : "room_empty";
            storageService.appendEvent(eventType, description);
        }
    }
}
