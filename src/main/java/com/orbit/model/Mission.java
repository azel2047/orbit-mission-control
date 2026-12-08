package com.orbit.model;

import com.orbit.util.ValidationUtil;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Space exploration mission mapped to the {@code missions} table, with optional joined display labels. */
public class Mission {

    private long missionId;
    private String missionCode;
    private String missionName;
    private Long spacecraftId;
    private long planetId;
    private Long createdBy;
    private String missionType;
    private LocalDate launchDate;
    private LocalDate returnDate;
    private MissionStatus missionStatus = MissionStatus.PLANNED;
    private Priority priority = Priority.MEDIUM;
    private String objectives;
    private BigDecimal budget;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Joined display fields populated by MissionDAO queries
    private String spacecraftName;
    private Integer spacecraftCapacity;
    private String planetName;
    private String createdByUsername;
    private int crewCount;

    public Mission() {
    }

    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (!ValidationUtil.isValidMissionCode(missionCode)) {
            errors.add("Mission code must be 3–30 uppercase letters/digits with optional hyphens (e.g. ARES-01).");
        }
        ValidationUtil.required(errors, missionName, "Mission name");
        ValidationUtil.maxLength(errors, missionName, 150, "Mission name");
        if (planetId <= 0) errors.add("Destination planet is required.");
        ValidationUtil.maxLength(errors, missionType, 50, "Mission type");
        if (launchDate != null && returnDate != null && returnDate.isBefore(launchDate)) {
            errors.add("Return date cannot precede launch date.");
        }
        ValidationUtil.nonNegative(errors, budget, "Budget");
        ValidationUtil.required(errors, missionStatus, "Mission status");
        return errors;
    }

    public long getMissionId() { return missionId; }
    public void setMissionId(long missionId) { this.missionId = missionId; }
    public String getMissionCode() { return missionCode; }
    public void setMissionCode(String missionCode) { this.missionCode = missionCode; }
    public String getMissionName() { return missionName; }
    public void setMissionName(String missionName) { this.missionName = missionName; }
    public Long getSpacecraftId() { return spacecraftId; }
    public void setSpacecraftId(Long spacecraftId) { this.spacecraftId = spacecraftId; }
    public long getPlanetId() { return planetId; }
    public void setPlanetId(long planetId) { this.planetId = planetId; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public String getMissionType() { return missionType; }
    public void setMissionType(String missionType) { this.missionType = missionType; }
    public LocalDate getLaunchDate() { return launchDate; }
    public void setLaunchDate(LocalDate launchDate) { this.launchDate = launchDate; }
    public LocalDate getReturnDate() { return returnDate; }
    public void setReturnDate(LocalDate returnDate) { this.returnDate = returnDate; }
    public MissionStatus getMissionStatus() { return missionStatus; }
    public void setMissionStatus(MissionStatus missionStatus) { this.missionStatus = missionStatus; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }
    public String getObjectives() { return objectives; }
    public void setObjectives(String objectives) { this.objectives = objectives; }
    public BigDecimal getBudget() { return budget; }
    public void setBudget(BigDecimal budget) { this.budget = budget; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public String getSpacecraftName() { return spacecraftName; }
    public void setSpacecraftName(String spacecraftName) { this.spacecraftName = spacecraftName; }
    public Integer getSpacecraftCapacity() { return spacecraftCapacity; }
    public void setSpacecraftCapacity(Integer spacecraftCapacity) { this.spacecraftCapacity = spacecraftCapacity; }
    public String getPlanetName() { return planetName; }
    public void setPlanetName(String planetName) { this.planetName = planetName; }
    public String getCreatedByUsername() { return createdByUsername; }
    public void setCreatedByUsername(String createdByUsername) { this.createdByUsername = createdByUsername; }
    public int getCrewCount() { return crewCount; }
    public void setCrewCount(int crewCount) { this.crewCount = crewCount; }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof Mission m && missionId > 0 && missionId == m.missionId);
    }

    @Override
    public int hashCode() { return Objects.hash(missionId); }

    @Override
    public String toString() {
        return missionCode + " — " + missionName;
    }
}
