package com.smartenergysaver;

public class AppState {
    private volatile boolean applianceState = true;
    private volatile boolean occupancy = false;

    public boolean isApplianceState() {
        return applianceState;
    }

    public void setApplianceState(boolean applianceState) {
        this.applianceState = applianceState;
    }

    public boolean isOccupancy() {
        return occupancy;
    }

    public void setOccupancy(boolean occupancy) {
        this.occupancy = occupancy;
    }
}
