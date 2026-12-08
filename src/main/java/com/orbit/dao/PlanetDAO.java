package com.orbit.dao;

import com.orbit.model.Planet;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface PlanetDAO {
    Planet create(Planet planet);
    Optional<Planet> findById(long id);
    Optional<Planet> findByName(String name);
    List<Planet> findAll();
    List<Planet> search(String keyword);
    List<Planet> filter(String keyword, String planetType);
    void update(Planet planet);
    void delete(long id);
    int countAll();
    Map<String, Integer> countByType();
}
