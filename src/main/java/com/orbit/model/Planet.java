package com.orbit.model;

import com.orbit.util.ValidationUtil;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Planetary / celestial destination mapped to the {@code planets} table. */
public class Planet {

    private long planetId;
    private String planetName;
    private String planetType;
    private BigDecimal distanceFromEarth;
    private BigDecimal gravity;
    private BigDecimal diameter;
    private String atmosphere;
    private String description;
    private String explorationStatus;

    public Planet() {
    }

    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        ValidationUtil.required(errors, planetName, "Destination name");
        ValidationUtil.maxLength(errors, planetName, 100, "Destination name");
        ValidationUtil.maxLength(errors, planetType, 50, "Type");
        ValidationUtil.maxLength(errors, explorationStatus, 30, "Exploration status");
        ValidationUtil.nonNegative(errors, distanceFromEarth, "Distance from Earth");
        ValidationUtil.nonNegative(errors, gravity, "Gravity");
        ValidationUtil.nonNegative(errors, diameter, "Diameter");
        return errors;
    }

    public long getPlanetId() { return planetId; }
    public void setPlanetId(long planetId) { this.planetId = planetId; }
    public String getPlanetName() { return planetName; }
    public void setPlanetName(String planetName) { this.planetName = planetName; }
    public String getPlanetType() { return planetType; }
    public void setPlanetType(String planetType) { this.planetType = planetType; }
    public BigDecimal getDistanceFromEarth() { return distanceFromEarth; }
    public void setDistanceFromEarth(BigDecimal distanceFromEarth) { this.distanceFromEarth = distanceFromEarth; }
    public BigDecimal getGravity() { return gravity; }
    public void setGravity(BigDecimal gravity) { this.gravity = gravity; }
    public BigDecimal getDiameter() { return diameter; }
    public void setDiameter(BigDecimal diameter) { this.diameter = diameter; }
    public String getAtmosphere() { return atmosphere; }
    public void setAtmosphere(String atmosphere) { this.atmosphere = atmosphere; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getExplorationStatus() { return explorationStatus; }
    public void setExplorationStatus(String explorationStatus) { this.explorationStatus = explorationStatus; }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof Planet p && planetId > 0 && planetId == p.planetId);
    }

    @Override
    public int hashCode() { return Objects.hash(planetId); }

    @Override
    public String toString() {
        return planetName + (planetType != null ? " — " + planetType : "");
    }
}
