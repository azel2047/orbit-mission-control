package com.orbit.dao;

import com.orbit.model.Mission;
import com.orbit.model.MissionStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface MissionDAO {
    Mission create(Mission mission);
    Optional<Mission> findById(long id);
    Optional<Mission> findByCode(String code);
    List<Mission> findAll();
    List<Mission> search(String keyword);
    List<Mission> filter(String keyword, MissionStatus status, Long planetId,
                         LocalDate launchFrom, LocalDate launchTo,
                         String sortBy, boolean ascending, int limit, int offset);
    int countFiltered(String keyword, MissionStatus status, Long planetId,
                      LocalDate launchFrom, LocalDate launchTo);
    List<Mission> findByPlanet(long planetId);
    List<Mission> findBySpacecraft(long spacecraftId);
    List<Mission> findUpcomingLaunches(int limit);
    void update(Mission mission);
    void updateStatus(long missionId, MissionStatus status);
    void delete(long id);
    int countAll();
    Map<MissionStatus, Integer> countByStatus();
}
