package com.orbit.service;

import com.orbit.dao.MissionDAO;
import com.orbit.dao.PlanetDAO;
import com.orbit.exception.BusinessRuleException;
import com.orbit.exception.ValidationException;
import com.orbit.model.Mission;
import com.orbit.model.Planet;
import com.orbit.session.UserSession;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public class PlanetService {

    private final PlanetDAO planetDAO;
    private final MissionDAO missionDAO;

    public PlanetService(PlanetDAO planetDAO, MissionDAO missionDAO) {
        this.planetDAO = planetDAO;
        this.missionDAO = missionDAO;
    }

    public List<Planet> findAll() {
        return planetDAO.findAll();
    }

    public List<Planet> filter(String keyword, String type) {
        return planetDAO.filter(keyword, type);
    }

    public Optional<Planet> findById(long id) {
        return planetDAO.findById(id);
    }

    public List<Mission> missionsForPlanet(long planetId) {
        return missionDAO.findByPlanet(planetId);
    }

    public Map<String, Integer> countByType() {
        return planetDAO.countByType();
    }

    public Planet create(Planet p) {
        UserSession.requireWriteAccess();
        List<String> errors = p.validate();
        if (!errors.isEmpty()) throw new ValidationException(errors);
        if (planetDAO.findByName(p.getPlanetName()).isPresent()) {
            throw new BusinessRuleException("A destination named '" + p.getPlanetName() + "' already exists.");
        }
        return planetDAO.create(p);
    }

    public void update(Planet p) {
        UserSession.requireWriteAccess();
        List<String> errors = p.validate();
        if (!errors.isEmpty()) throw new ValidationException(errors);
        planetDAO.update(p);
    }

    public void delete(long id) {
        UserSession.requireWriteAccess();
        List<Mission> missions = missionDAO.findByPlanet(id);
        if (!missions.isEmpty()) {
            throw new BusinessRuleException(
                    "Cannot delete destination targeted by " + missions.size() + " mission(s).");
        }
        planetDAO.delete(id);
    }
}
