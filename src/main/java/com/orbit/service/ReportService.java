package com.orbit.service;

import com.orbit.dao.AstronautDAO;
import com.orbit.dao.MissionCrewDAO;
import com.orbit.dao.MissionDAO;
import com.orbit.dao.MissionLogDAO;
import com.orbit.dao.SpacecraftDAO;
import com.orbit.model.Astronaut;
import com.orbit.model.Mission;
import com.orbit.model.MissionCrew;
import com.orbit.model.MissionLog;
import com.orbit.model.MissionStatus;
import com.orbit.model.Spacecraft;
import com.orbit.util.DateUtil;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Analytical summaries and CSV exports backed by live PostgreSQL queries. */
public class ReportService {

    public record ReportSummary(
            int totalMissions,
            double completionRatePercent,
            Map<MissionStatus, Integer> statusBreakdown,
            Map<String, Integer> spacecraftUsage,
            Map<String, Integer> astronautParticipation,
            List<Mission> missions,
            List<MissionLog> logs
    ) {}

    private final MissionDAO missionDAO;
    private final AstronautDAO astronautDAO;
    private final SpacecraftDAO spacecraftDAO;
    private final MissionCrewDAO crewDAO;
    private final MissionLogDAO logDAO;

    public ReportService(MissionDAO missionDAO, AstronautDAO astronautDAO, SpacecraftDAO spacecraftDAO,
                         MissionCrewDAO crewDAO, MissionLogDAO logDAO) {
        this.missionDAO = missionDAO;
        this.astronautDAO = astronautDAO;
        this.spacecraftDAO = spacecraftDAO;
        this.crewDAO = crewDAO;
        this.logDAO = logDAO;
    }

    public ReportSummary buildSummary() {
        List<Mission> missions = missionDAO.findAll();
        Map<MissionStatus, Integer> byStatus = missionDAO.countByStatus();
        int completed = byStatus.getOrDefault(MissionStatus.COMPLETED, 0);
        int failed = byStatus.getOrDefault(MissionStatus.FAILED, 0);
        int cancelled = byStatus.getOrDefault(MissionStatus.CANCELLED, 0);
        int finished = completed + failed + cancelled;
        double rate = finished == 0 ? 0.0 : (completed * 100.0) / finished;

        Map<String, Integer> craftUsage = new LinkedHashMap<>();
        for (Spacecraft s : spacecraftDAO.findAll()) {
            craftUsage.put(s.getSpacecraftName(), missionDAO.findBySpacecraft(s.getSpacecraftId()).size());
        }

        Map<String, Integer> astroPart = new LinkedHashMap<>();
        List<MissionCrew> allCrews = crewDAO.findAll();
        for (Astronaut a : astronautDAO.findAll()) {
            int count = (int) allCrews.stream().filter(c -> c.getAstronautId() == a.getAstronautId()).count();
            astroPart.put(a.getFullName(), count);
        }

        return new ReportSummary(
                missions.size(), rate, byStatus, craftUsage, astroPart, missions, logDAO.findAll());
    }

    public void exportMissionsCsv(Path target) throws IOException {
        List<Mission> missions = missionDAO.findAll();
        try (BufferedWriter w = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
            w.write("Mission Code,Mission Name,Destination,Spacecraft,Type,Launch Date,Return Date,Status,Priority,Crew Count,Budget USD\n");
            for (Mission m : missions) {
                w.write(String.join(",",
                        csv(m.getMissionCode()),
                        csv(m.getMissionName()),
                        csv(m.getPlanetName()),
                        csv(m.getSpacecraftName()),
                        csv(m.getMissionType()),
                        csv(m.getLaunchDate() != null ? m.getLaunchDate().toString() : ""),
                        csv(m.getReturnDate() != null ? m.getReturnDate().toString() : ""),
                        csv(m.getMissionStatus().name()),
                        csv(m.getPriority() != null ? m.getPriority().name() : ""),
                        String.valueOf(m.getCrewCount()),
                        csv(m.getBudget() != null ? m.getBudget().toPlainString() : "")));
                w.write('\n');
            }
        }
    }

    public void exportLogsCsv(Path target) throws IOException {
        List<MissionLog> logs = logDAO.findAll();
        try (BufferedWriter w = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
            w.write("Log ID,Date,Mission Code,Type,Severity,Title,Description,Author\n");
            for (MissionLog l : logs) {
                w.write(String.join(",",
                        String.valueOf(l.getLogId()),
                        csv(DateUtil.formatDateTime(l.getLogDate())),
                        csv(l.getMissionCode()),
                        csv(l.getLogType()),
                        csv(l.getSeverity().name()),
                        csv(l.getTitle()),
                        csv(l.getDescription()),
                        csv(l.getCreatedByUsername())));
                w.write('\n');
            }
        }
    }

    public void exportAstronautsCsv(Path target) throws IOException {
        List<Astronaut> list = astronautDAO.findAll();
        try (BufferedWriter w = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
            w.write("Astronaut ID,Full Name,Nationality,Gender,Date of Birth,Specialization,Experience Years,Medical Status,Status\n");
            for (Astronaut a : list) {
                w.write(String.join(",",
                        String.valueOf(a.getAstronautId()),
                        csv(a.getFullName()),
                        csv(a.getNationality()),
                        csv(a.getGender()),
                        csv(a.getDateOfBirth() != null ? a.getDateOfBirth().toString() : ""),
                        csv(a.getSpecialization()),
                        String.valueOf(a.getExperienceYears()),
                        csv(a.getMedicalStatus() != null ? a.getMedicalStatus().name() : ""),
                        csv(a.getStatus().name())));
                w.write('\n');
            }
        }
    }

    private static String csv(String v) {
        if (v == null) return "";
        boolean quote = v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r");
        String escaped = v.replace("\"", "\"\"");
        return quote ? "\"" + escaped + "\"" : escaped;
    }
}
