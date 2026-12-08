package com.orbit.model;

import com.orbit.util.ValidationUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Operational mission activity log mapped to the {@code mission_logs} table. */
public class MissionLog {

    private long logId;
    private long missionId;
    private Long createdBy;
    private LocalDateTime logDate;
    private String logType;
    private Severity severity = Severity.INFO;
    private String title;
    private String description;

    // Joined display fields
    private String missionCode;
    private String missionName;
    private String createdByUsername;

    public MissionLog() {
    }

    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (missionId <= 0) errors.add("Mission is required.");
        ValidationUtil.required(errors, title, "Title");
        ValidationUtil.maxLength(errors, title, 150, "Title");
        ValidationUtil.required(errors, logType, "Log type");
        ValidationUtil.maxLength(errors, logType, 50, "Log type");
        ValidationUtil.required(errors, severity, "Severity");
        ValidationUtil.required(errors, description, "Description");
        return errors;
    }

    public long getLogId() { return logId; }
    public void setLogId(long logId) { this.logId = logId; }
    public long getMissionId() { return missionId; }
    public void setMissionId(long missionId) { this.missionId = missionId; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getLogDate() { return logDate; }
    public void setLogDate(LocalDateTime logDate) { this.logDate = logDate; }
    public String getLogType() { return logType; }
    public void setLogType(String logType) { this.logType = logType; }
    public Severity getSeverity() { return severity; }
    public void setSeverity(Severity severity) { this.severity = severity; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getMissionCode() { return missionCode; }
    public void setMissionCode(String missionCode) { this.missionCode = missionCode; }
    public String getMissionName() { return missionName; }
    public void setMissionName(String missionName) { this.missionName = missionName; }
    public String getCreatedByUsername() { return createdByUsername; }
    public void setCreatedByUsername(String createdByUsername) { this.createdByUsername = createdByUsername; }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof MissionLog l && logId > 0 && logId == l.logId);
    }

    @Override
    public int hashCode() { return Objects.hash(logId); }
}
