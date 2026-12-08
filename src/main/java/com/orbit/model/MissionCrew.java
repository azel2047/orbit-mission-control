package com.orbit.model;

import com.orbit.util.ValidationUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Crew assignment row mapped to the {@code mission_crews} table. */
public class MissionCrew {

    private long crewId;
    private long missionId;
    private long astronautId;
    private String crewRole;
    private LocalDateTime assignedAt;

    // Joined display fields
    private String missionCode;
    private String missionName;
    private MissionStatus missionStatus;
    private String astronautName;
    private String astronautSpecialization;
    private AstronautStatus astronautStatus;

    public MissionCrew() {
    }

    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (missionId <= 0) errors.add("Mission is required.");
        if (astronautId <= 0) errors.add("Astronaut is required.");
        ValidationUtil.required(errors, crewRole, "Crew role");
        ValidationUtil.maxLength(errors, crewRole, 50, "Crew role");
        return errors;
    }

    public long getCrewId() { return crewId; }
    public void setCrewId(long crewId) { this.crewId = crewId; }
    public long getMissionId() { return missionId; }
    public void setMissionId(long missionId) { this.missionId = missionId; }
    public long getAstronautId() { return astronautId; }
    public void setAstronautId(long astronautId) { this.astronautId = astronautId; }
    public String getCrewRole() { return crewRole; }
    public void setCrewRole(String crewRole) { this.crewRole = crewRole; }
    public LocalDateTime getAssignedAt() { return assignedAt; }
    public void setAssignedAt(LocalDateTime assignedAt) { this.assignedAt = assignedAt; }
    public String getMissionCode() { return missionCode; }
    public void setMissionCode(String missionCode) { this.missionCode = missionCode; }
    public String getMissionName() { return missionName; }
    public void setMissionName(String missionName) { this.missionName = missionName; }
    public MissionStatus getMissionStatus() { return missionStatus; }
    public void setMissionStatus(MissionStatus missionStatus) { this.missionStatus = missionStatus; }
    public String getAstronautName() { return astronautName; }
    public void setAstronautName(String astronautName) { this.astronautName = astronautName; }
    public String getAstronautSpecialization() { return astronautSpecialization; }
    public void setAstronautSpecialization(String astronautSpecialization) { this.astronautSpecialization = astronautSpecialization; }
    public AstronautStatus getAstronautStatus() { return astronautStatus; }
    public void setAstronautStatus(AstronautStatus astronautStatus) { this.astronautStatus = astronautStatus; }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof MissionCrew c && crewId > 0 && crewId == c.crewId);
    }

    @Override
    public int hashCode() { return Objects.hash(crewId); }
}
