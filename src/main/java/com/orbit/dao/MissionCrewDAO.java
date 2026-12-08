package com.orbit.dao;

import com.orbit.model.MissionCrew;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MissionCrewDAO {
    MissionCrew create(MissionCrew crew);
    Optional<MissionCrew> findById(long id);
    List<MissionCrew> findAll();
    List<MissionCrew> findByMission(long missionId);
    List<MissionCrew> findByAstronaut(long astronautId);
    boolean exists(long missionId, long astronautId);
    int countByMission(long missionId);
    /** Active missions (excluding {@code excludeMissionId}) assigned to the astronaut whose dates overlap [start, end]. */
    List<MissionCrew> findOverlappingActiveAssignments(long astronautId, LocalDate start, LocalDate end, long excludeMissionId);
    void updateRole(long crewId, String crewRole);
    void delete(long id);
    int countAll();
}
