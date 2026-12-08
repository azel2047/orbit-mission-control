package com.orbit.service;

import com.orbit.dao.AstronautDAO;
import com.orbit.dao.MissionCrewDAO;
import com.orbit.dao.MissionDAO;
import com.orbit.dao.MissionLogDAO;
import com.orbit.dao.PlanetDAO;
import com.orbit.dao.SpacecraftDAO;
import com.orbit.db.Database;
import com.orbit.exception.BusinessRuleException;
import com.orbit.exception.ValidationException;
import com.orbit.model.Astronaut;
import com.orbit.model.AstronautStatus;
import com.orbit.model.Mission;
import com.orbit.model.MissionCrew;
import com.orbit.model.MissionLog;
import com.orbit.model.MissionStatus;
import com.orbit.model.Severity;
import com.orbit.model.Spacecraft;
import com.orbit.session.UserSession;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Mission operations, crew assignments and operational logs.
 * Enforces all ORBIT business rules in the service layer and uses transactions
 * whenever multiple tables are updated together.
 */
public class MissionService {

    private final Database db;
    private final MissionDAO missionDAO;
    private final MissionCrewDAO crewDAO;
    private final MissionLogDAO logDAO;
    private final AstronautDAO astronautDAO;
    private final SpacecraftDAO spacecraftDAO;
    private final PlanetDAO planetDAO;

    public MissionService(Database db, MissionDAO missionDAO, MissionCrewDAO crewDAO,
                          MissionLogDAO logDAO, AstronautDAO astronautDAO,
                          SpacecraftDAO spacecraftDAO, PlanetDAO planetDAO) {
        this.db = db;
        this.missionDAO = missionDAO;
        this.crewDAO = crewDAO;
        this.logDAO = logDAO;
        this.astronautDAO = astronautDAO;
        this.spacecraftDAO = spacecraftDAO;
        this.planetDAO = planetDAO;
    }

    // ---- Queries ---------------------------------------------------------

    public List<Mission> findAll() { return missionDAO.findAll(); }
    public Optional<Mission> findById(long id) { return missionDAO.findById(id); }

    public List<Mission> filter(String keyword, MissionStatus status, Long planetId,
                                LocalDate launchFrom, LocalDate launchTo,
                                String sortBy, boolean ascending, int limit, int offset) {
        return missionDAO.filter(keyword, status, planetId, launchFrom, launchTo, sortBy, ascending, limit, offset);
    }

    public int countFiltered(String keyword, MissionStatus status, Long planetId,
                             LocalDate launchFrom, LocalDate launchTo) {
        return missionDAO.countFiltered(keyword, status, planetId, launchFrom, launchTo);
    }

    public List<MissionCrew> crewForMission(long missionId) {
        return crewDAO.findByMission(missionId);
    }

    public List<MissionLog> logsForMission(long missionId) {
        return logDAO.findByMission(missionId);
    }

    public List<MissionLog> filterLogs(Long missionId, Severity severity, String logType, String keyword) {
        return logDAO.filter(missionId, severity, logType, keyword);
    }

    // ---- Mission CRUD ----------------------------------------------------

    public Mission createMission(Mission m) {
        UserSession.requireWriteAccess();
        if (m.getMissionCode() != null) m.setMissionCode(m.getMissionCode().trim().toUpperCase());
        List<String> errors = m.validate();
        if (!errors.isEmpty()) throw new ValidationException(errors);

        if (missionDAO.findByCode(m.getMissionCode()).isPresent()) {
            throw new BusinessRuleException("Mission code '" + m.getMissionCode() + "' already exists.");
        }
        planetDAO.findById(m.getPlanetId())
                .orElseThrow(() -> new BusinessRuleException("Selected destination does not exist."));
        if (m.getSpacecraftId() != null) {
            Spacecraft sc = spacecraftDAO.findById(m.getSpacecraftId())
                    .orElseThrow(() -> new BusinessRuleException("Selected spacecraft does not exist."));
            if (!sc.isOperational()) {
                throw new BusinessRuleException("Spacecraft '" + sc.getSpacecraftName() + "' is "
                        + sc.getOperationalStatus().label() + " and cannot be assigned.");
            }
        }
        m.setCreatedBy(UserSession.requireUser().getUserId());

        return db.inTransaction(conn -> {
            Mission created = missionDAO.create(m);
            MissionLog entry = new MissionLog();
            entry.setMissionId(created.getMissionId());
            entry.setCreatedBy(UserSession.requireUser().getUserId());
            entry.setLogType("PLANNING");
            entry.setSeverity(Severity.INFO);
            entry.setTitle("Mission created");
            entry.setDescription("Mission " + created.getMissionCode() + " (" + created.getMissionName()
                    + ") registered targeting " + created.getPlanetName() + ".");
            logDAO.create(entry);
            return created;
        });
    }

    public void updateMission(Mission m) {
        UserSession.requireWriteAccess();
        if (m.getMissionCode() != null) m.setMissionCode(m.getMissionCode().trim().toUpperCase());
        List<String> errors = m.validate();
        if (!errors.isEmpty()) throw new ValidationException(errors);

        Mission existing = missionDAO.findById(m.getMissionId())
                .orElseThrow(() -> new BusinessRuleException("Mission not found."));
        missionDAO.findByCode(m.getMissionCode()).ifPresent(other -> {
            if (other.getMissionId() != m.getMissionId()) {
                throw new BusinessRuleException("Mission code '" + m.getMissionCode() + "' is already used.");
            }
        });
        planetDAO.findById(m.getPlanetId())
                .orElseThrow(() -> new BusinessRuleException("Selected destination does not exist."));

        if (m.getSpacecraftId() != null) {
            Spacecraft sc = spacecraftDAO.findById(m.getSpacecraftId())
                    .orElseThrow(() -> new BusinessRuleException("Selected spacecraft does not exist."));
            boolean changedCraft = !m.getSpacecraftId().equals(existing.getSpacecraftId());
            if (changedCraft && !sc.isOperational()) {
                throw new BusinessRuleException("Spacecraft '" + sc.getSpacecraftName() + "' is not operational.");
            }
            int currentCrew = crewDAO.countByMission(m.getMissionId());
            if (currentCrew > sc.getCapacity()) {
                throw new BusinessRuleException("Spacecraft capacity (" + sc.getCapacity()
                        + ") is smaller than the currently assigned crew (" + currentCrew + ").");
            }
        }
        if (m.getCreatedBy() == null) m.setCreatedBy(existing.getCreatedBy());
        missionDAO.update(m);
    }

    /**
     * Transitions mission status inside a transaction, updating spacecraft launch count,
     * astronaut availability and appending an operational log entry.
     */
    public void changeMissionStatus(long missionId, MissionStatus target) {
        UserSession.requireWriteAccess();
        Mission m = missionDAO.findById(missionId)
                .orElseThrow(() -> new BusinessRuleException("Mission not found."));
        if (m.getMissionStatus() == target) return;
        if (!m.getMissionStatus().canTransitionTo(target)) {
            throw new BusinessRuleException("Cannot transition mission from "
                    + m.getMissionStatus().label() + " to " + target.label() + ".");
        }
        if (target == MissionStatus.IN_PROGRESS && m.getSpacecraftId() == null) {
            throw new BusinessRuleException("Assign an operational spacecraft before launching the mission.");
        }

        db.inTransaction(conn -> {
            missionDAO.updateStatus(missionId, target);
            List<MissionCrew> crew = crewDAO.findByMission(missionId);
            if (target == MissionStatus.IN_PROGRESS) {
                if (m.getSpacecraftId() != null) {
                    spacecraftDAO.incrementLaunchCount(m.getSpacecraftId());
                }
                for (MissionCrew c : crew) {
                    astronautDAO.updateStatus(c.getAstronautId(), AstronautStatus.ON_MISSION);
                }
            } else if (target.isTerminal()) {
                for (MissionCrew c : crew) {
                    boolean onAnotherInProgress = crewDAO.findByAstronaut(c.getAstronautId()).stream()
                            .anyMatch(other -> other.getMissionId() != missionId
                                    && other.getMissionStatus() == MissionStatus.IN_PROGRESS);
                    if (!onAnotherInProgress && c.getAstronautStatus() == AstronautStatus.ON_MISSION) {
                        astronautDAO.updateStatus(c.getAstronautId(), AstronautStatus.AVAILABLE);
                    }
                }
            }

            MissionLog logEntry = new MissionLog();
            logEntry.setMissionId(missionId);
            logEntry.setCreatedBy(UserSession.requireUser().getUserId());
            logEntry.setLogType(target == MissionStatus.IN_PROGRESS ? "LAUNCH" : "STATUS");
            logEntry.setSeverity(switch (target) {
                case COMPLETED, IN_PROGRESS -> Severity.SUCCESS;
                case FAILED -> Severity.CRITICAL;
                case CANCELLED -> Severity.WARNING;
                default -> Severity.INFO;
            });
            logEntry.setTitle("Status changed to " + target.label());
            logEntry.setDescription("Mission " + m.getMissionCode() + " transitioned from "
                    + m.getMissionStatus().label() + " to " + target.label() + ".");
            logDAO.create(logEntry);
            return null;
        });
    }

    public void deleteMission(long missionId) {
        UserSession.requireWriteAccess();
        Mission m = missionDAO.findById(missionId)
                .orElseThrow(() -> new BusinessRuleException("Mission not found."));
        if (m.getMissionStatus() == MissionStatus.IN_PROGRESS) {
            throw new BusinessRuleException("An in-progress mission cannot be deleted. Complete or fail it first.");
        }
        missionDAO.delete(missionId);
    }

    // ---- Crew assignment (business rules 1–5) ----------------------------

    public MissionCrew assignCrew(long missionId, long astronautId, String crewRole) {
        UserSession.requireWriteAccess();
        MissionCrew candidate = new MissionCrew();
        candidate.setMissionId(missionId);
        candidate.setAstronautId(astronautId);
        candidate.setCrewRole(crewRole != null ? crewRole.trim() : null);
        List<String> errors = candidate.validate();
        if (!errors.isEmpty()) throw new ValidationException(errors);

        Mission mission = missionDAO.findById(missionId)
                .orElseThrow(() -> new BusinessRuleException("Mission not found."));
        if (mission.getMissionStatus().isTerminal()) {
            throw new BusinessRuleException("Cannot assign crew to a " + mission.getMissionStatus().label() + " mission.");
        }
        if (mission.getSpacecraftId() == null) {
            throw new BusinessRuleException("Assign an operational spacecraft to the mission before adding crew.");
        }
        Spacecraft sc = spacecraftDAO.findById(mission.getSpacecraftId())
                .orElseThrow(() -> new BusinessRuleException("Assigned spacecraft not found."));
        if (!sc.isOperational()) {
            throw new BusinessRuleException("Spacecraft '" + sc.getSpacecraftName() + "' is not operational.");
        }
        if (sc.getCapacity() <= 0) {
            throw new BusinessRuleException("Spacecraft '" + sc.getSpacecraftName() + "' is uncrewed (capacity 0).");
        }
        int currentCount = crewDAO.countByMission(missionId);
        if (currentCount >= sc.getCapacity()) {
            throw new BusinessRuleException("Crew capacity reached (" + currentCount + "/" + sc.getCapacity() + ").");
        }

        Astronaut astro = astronautDAO.findById(astronautId)
                .orElseThrow(() -> new BusinessRuleException("Astronaut not found."));
        if (astro.getStatus() != AstronautStatus.AVAILABLE) {
            throw new BusinessRuleException("Astronaut '" + astro.getFullName() + "' is "
                    + astro.getStatus().label() + " (must be Available).");
        }
        if (crewDAO.exists(missionId, astronautId)) {
            throw new BusinessRuleException("Astronaut '" + astro.getFullName() + "' is already assigned to this mission.");
        }
        List<MissionCrew> overlaps = crewDAO.findOverlappingActiveAssignments(
                astronautId, mission.getLaunchDate(), mission.getReturnDate(), missionId);
        if (!overlaps.isEmpty()) {
            MissionCrew conflict = overlaps.get(0);
            throw new BusinessRuleException("Schedule conflict: " + astro.getFullName()
                    + " is already assigned to overlapping active mission " + conflict.getMissionCode() + ".");
        }

        return db.inTransaction(conn -> {
            MissionCrew created = crewDAO.create(candidate);
            if (mission.getMissionStatus() == MissionStatus.IN_PROGRESS) {
                astronautDAO.updateStatus(astronautId, AstronautStatus.ON_MISSION);
            }
            MissionLog entry = new MissionLog();
            entry.setMissionId(missionId);
            entry.setCreatedBy(UserSession.requireUser().getUserId());
            entry.setLogType("CREW");
            entry.setSeverity(Severity.INFO);
            entry.setTitle("Crew member assigned");
            entry.setDescription(astro.getFullName() + " assigned as " + candidate.getCrewRole() + ".");
            logDAO.create(entry);
            return created;
        });
    }

    public void removeCrew(long crewId) {
        UserSession.requireWriteAccess();
        MissionCrew existing = crewDAO.findById(crewId)
                .orElseThrow(() -> new BusinessRuleException("Crew assignment not found."));
        Mission mission = missionDAO.findById(existing.getMissionId())
                .orElseThrow(() -> new BusinessRuleException("Mission not found."));
        if (mission.getMissionStatus().isTerminal()) {
            throw new BusinessRuleException("Cannot modify crew of a " + mission.getMissionStatus().label() + " mission.");
        }
        db.inTransaction(conn -> {
            crewDAO.delete(crewId);
            if (existing.getAstronautStatus() == AstronautStatus.ON_MISSION) {
                boolean stillOnActive = crewDAO.findByAstronaut(existing.getAstronautId()).stream()
                        .anyMatch(c -> c.getMissionStatus() == MissionStatus.IN_PROGRESS);
                if (!stillOnActive) {
                    astronautDAO.updateStatus(existing.getAstronautId(), AstronautStatus.AVAILABLE);
                }
            }
            MissionLog entry = new MissionLog();
            entry.setMissionId(existing.getMissionId());
            entry.setCreatedBy(UserSession.requireUser().getUserId());
            entry.setLogType("CREW");
            entry.setSeverity(Severity.INFO);
            entry.setTitle("Crew member removed");
            entry.setDescription(existing.getAstronautName() + " (" + existing.getCrewRole() + ") removed from crew.");
            logDAO.create(entry);
            return null;
        });
    }

    // ---- Mission logs ----------------------------------------------------

    public MissionLog createLog(MissionLog entry) {
        UserSession.requireWriteAccess();
        List<String> errors = entry.validate();
        if (!errors.isEmpty()) throw new ValidationException(errors);
        missionDAO.findById(entry.getMissionId())
                .orElseThrow(() -> new BusinessRuleException("Referenced mission does not exist."));
        entry.setCreatedBy(UserSession.requireUser().getUserId());
        return logDAO.create(entry);
    }

    public void deleteLog(long logId) {
        UserSession.requireWriteAccess();
        logDAO.delete(logId);
    }
}
