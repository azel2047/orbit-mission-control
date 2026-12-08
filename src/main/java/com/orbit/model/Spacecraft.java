package com.orbit.model;

import com.orbit.util.ValidationUtil;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Spacecraft record mapped to the {@code spacecrafts} table. */
public class Spacecraft {

    private long spacecraftId;
    private String spacecraftName;
    private String model;
    private String manufacturer;
    private int capacity;
    private BigDecimal fuelCapacity;
    private int launchCount;
    private SpacecraftStatus operationalStatus = SpacecraftStatus.OPERATIONAL;
    private String description;
    private LocalDateTime createdAt;

    public Spacecraft() {
    }

    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        ValidationUtil.required(errors, spacecraftName, "Spacecraft name");
        ValidationUtil.maxLength(errors, spacecraftName, 100, "Spacecraft name");
        ValidationUtil.maxLength(errors, model, 100, "Model");
        ValidationUtil.maxLength(errors, manufacturer, 100, "Manufacturer");
        ValidationUtil.range(errors, capacity, 0, 100, "Crew capacity");
        ValidationUtil.nonNegative(errors, fuelCapacity, "Fuel capacity");
        if (launchCount < 0) errors.add("Launch count cannot be negative.");
        ValidationUtil.required(errors, operationalStatus, "Operational status");
        return errors;
    }

    public boolean isOperational() {
        return operationalStatus == SpacecraftStatus.OPERATIONAL;
    }

    public long getSpacecraftId() { return spacecraftId; }
    public void setSpacecraftId(long spacecraftId) { this.spacecraftId = spacecraftId; }
    public String getSpacecraftName() { return spacecraftName; }
    public void setSpacecraftName(String spacecraftName) { this.spacecraftName = spacecraftName; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public String getManufacturer() { return manufacturer; }
    public void setManufacturer(String manufacturer) { this.manufacturer = manufacturer; }
    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }
    public BigDecimal getFuelCapacity() { return fuelCapacity; }
    public void setFuelCapacity(BigDecimal fuelCapacity) { this.fuelCapacity = fuelCapacity; }
    public int getLaunchCount() { return launchCount; }
    public void setLaunchCount(int launchCount) { this.launchCount = launchCount; }
    public SpacecraftStatus getOperationalStatus() { return operationalStatus; }
    public void setOperationalStatus(SpacecraftStatus operationalStatus) { this.operationalStatus = operationalStatus; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof Spacecraft s && spacecraftId > 0 && spacecraftId == s.spacecraftId);
    }

    @Override
    public int hashCode() { return Objects.hash(spacecraftId); }

    @Override
    public String toString() {
        return spacecraftName + (model != null ? " (" + model + ")" : "");
    }
}
