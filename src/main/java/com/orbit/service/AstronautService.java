package com.orbit.service;

import com.orbit.dao.AstronautDAO;
import com.orbit.dao.MissionCrewDAO;
import com.orbit.exception.BusinessRuleException;
import com.orbit.exception.ValidationException;
import com.orbit.model.Astronaut;
import com.orbit.model.AstronautStatus;
import com.orbit.model.MissionCrew;
import com.orbit.session.UserSession;

import java.util.List;
import java.util.Optional;

public class AstronautService {

    private final AstronautDAO astronautDAO;
    private final MissionCrewDAO crewDAO;

    public AstronautService(AstronautDAO astronautDAO, MissionCrewDAO crewDAO) {
        this.astronautDAO = astronautDAO;
        this.crewDAO = crewDAO;
    }

    public List<Astronaut> findAll() {
        return astronautDAO.findAll();
    }

    public List<Astronaut> filter(String keyword, AstronautStatus status) {
        return astronautDAO.filter(keyword, status);
    }

    public Optional<Astronaut> findById(long id) {
        return astronautDAO.findById(id);
    }

    public List<MissionCrew> missionHistory(long astronautId) {
        return crewDAO.findByAstronaut(astronautId);
    }

    public Astronaut create(Astronaut a) {
        UserSession.requireWriteAccess();
        List<String> errors = a.validate();
        if (!errors.isEmpty()) throw new ValidationException(errors);
        return astronautDAO.create(a);
    }

    public void update(Astronaut a) {
        UserSession.requireWriteAccess();
        List<String> errors = a.validate();
        if (!errors.isEmpty()) throw new ValidationException(errors);
        astronautDAO.update(a);
    }

    public void delete(long id) {
        UserSession.requireWriteAccess();
        List<MissionCrew> assignments = crewDAO.findByAstronaut(id);
        if (!assignments.isEmpty()) {
            throw new BusinessRuleException(
                    "Cannot delete astronaut with existing mission history (" + assignments.size() + " assignment(s)).");
        }
        astronautDAO.delete(id);
    }
}
