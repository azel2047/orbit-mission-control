package com.orbit.service;

import com.orbit.dao.MissionDAO;
import com.orbit.dao.SpacecraftDAO;
import com.orbit.exception.BusinessRuleException;
import com.orbit.exception.ValidationException;
import com.orbit.model.Mission;
import com.orbit.model.Spacecraft;
import com.orbit.model.SpacecraftStatus;
import com.orbit.session.UserSession;

import java.util.List;
import java.util.Optional;

public class SpacecraftService {

    private final SpacecraftDAO spacecraftDAO;
    private final MissionDAO missionDAO;

    public SpacecraftService(SpacecraftDAO spacecraftDAO, MissionDAO missionDAO) {
        this.spacecraftDAO = spacecraftDAO;
        this.missionDAO = missionDAO;
    }

    public List<Spacecraft> findAll() {
        return spacecraftDAO.findAll();
    }

    public List<Spacecraft> filter(String keyword, SpacecraftStatus status) {
        return spacecraftDAO.filter(keyword, status);
    }

    public Optional<Spacecraft> findById(long id) {
        return spacecraftDAO.findById(id);
    }

    public List<Mission> launchHistory(long spacecraftId) {
        return missionDAO.findBySpacecraft(spacecraftId);
    }

    public Spacecraft create(Spacecraft s) {
        UserSession.requireWriteAccess();
        List<String> errors = s.validate();
        if (!errors.isEmpty()) throw new ValidationException(errors);
        return spacecraftDAO.create(s);
    }

    public void update(Spacecraft s) {
        UserSession.requireWriteAccess();
        List<String> errors = s.validate();
        if (!errors.isEmpty()) throw new ValidationException(errors);
        spacecraftDAO.update(s);
    }

    public void delete(long id) {
        UserSession.requireWriteAccess();
        List<Mission> missions = missionDAO.findBySpacecraft(id);
        if (!missions.isEmpty()) {
            throw new BusinessRuleException(
                    "Cannot delete spacecraft referenced by " + missions.size() + " mission(s).");
        }
        spacecraftDAO.delete(id);
    }
}
