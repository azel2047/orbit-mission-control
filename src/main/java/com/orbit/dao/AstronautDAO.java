package com.orbit.dao;

import com.orbit.model.Astronaut;
import com.orbit.model.AstronautStatus;

import java.util.List;
import java.util.Optional;

public interface AstronautDAO {
    Astronaut create(Astronaut astronaut);
    Optional<Astronaut> findById(long id);
    List<Astronaut> findAll();
    List<Astronaut> search(String keyword);
    List<Astronaut> filter(String keyword, AstronautStatus status);
    void update(Astronaut astronaut);
    void updateStatus(long astronautId, AstronautStatus status);
    void delete(long id);
    int countAll();
    int countByStatus(AstronautStatus status);
}
