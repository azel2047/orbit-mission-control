package com.orbit.dao;

import com.orbit.model.MissionLog;
import com.orbit.model.Severity;

import java.util.List;
import java.util.Optional;

public interface MissionLogDAO {
    MissionLog create(MissionLog log);
    Optional<MissionLog> findById(long id);
    List<MissionLog> findAll();
    List<MissionLog> findRecent(int limit);
    List<MissionLog> findByMission(long missionId);
    List<MissionLog> filter(Long missionId, Severity severity, String logType, String keyword);
    void update(MissionLog log);
    void delete(long id);
    int countAll();
    int countBySeverity(Severity severity);
}
