package com.orbit.dao;

import com.orbit.model.Spacecraft;
import com.orbit.model.SpacecraftStatus;

import java.util.List;
import java.util.Optional;

public interface SpacecraftDAO {
    Spacecraft create(Spacecraft spacecraft);
    Optional<Spacecraft> findById(long id);
    List<Spacecraft> findAll();
    List<Spacecraft> search(String keyword);
    List<Spacecraft> filter(String keyword, SpacecraftStatus status);
    void update(Spacecraft spacecraft);
    void incrementLaunchCount(long spacecraftId);
    void delete(long id);
    int countAll();
    int countByStatus(SpacecraftStatus status);
}
