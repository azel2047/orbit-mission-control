package com.orbit.service;

import com.orbit.dao.AstronautDAO;
import com.orbit.dao.MissionDAO;
import com.orbit.dao.MissionLogDAO;
import com.orbit.dao.PlanetDAO;
import com.orbit.dao.SpacecraftDAO;
import com.orbit.model.AstronautStatus;
import com.orbit.model.Mission;
import com.orbit.model.MissionLog;
import com.orbit.model.MissionStatus;
import com.orbit.model.Severity;
import com.orbit.model.SpacecraftStatus;

import java.util.List;
import java.util.Map;

/** Aggregates live PostgreSQL metrics and lists for the main dashboard. */
public class DashboardService {

    public record DashboardSnapshot(
            int totalMissions,
            int activeMissions,
            int completedMissions,
            int availableAstronauts,
            int totalAstronauts,
            int operationalSpacecraft,
            int totalSpacecraft,
            int criticalAlerts,
            Mission featuredMission,
            Mission nextLaunch,
            List<Mission> activeMissionList,
            List<Mission> upcomingLaunches,
            List<MissionLog> recentLogs,
            Map<MissionStatus, Integer> missionsByStatus,
            Map<String, Integer> destinationsByType
    ) {}

    private final MissionDAO missionDAO;
    private final AstronautDAO astronautDAO;
    private final SpacecraftDAO spacecraftDAO;
    private final PlanetDAO planetDAO;
    private final MissionLogDAO logDAO;

    public DashboardService(MissionDAO missionDAO, AstronautDAO astronautDAO,
                            SpacecraftDAO spacecraftDAO, PlanetDAO planetDAO, MissionLogDAO logDAO) {
        this.missionDAO = missionDAO;
        this.astronautDAO = astronautDAO;
        this.spacecraftDAO = spacecraftDAO;
        this.planetDAO = planetDAO;
        this.logDAO = logDAO;
    }

    public DashboardSnapshot loadSnapshot() {
        Map<MissionStatus, Integer> byStatus = missionDAO.countByStatus();
        int total = missionDAO.countAll();
        int active = byStatus.getOrDefault(MissionStatus.IN_PROGRESS, 0)
                + byStatus.getOrDefault(MissionStatus.READY, 0)
                + byStatus.getOrDefault(MissionStatus.PREPARATION, 0);
        int completed = byStatus.getOrDefault(MissionStatus.COMPLETED, 0);

        List<Mission> inProgress = missionDAO.filter(null, MissionStatus.IN_PROGRESS, null, null, null, "priority", false, 10, 0);
        List<Mission> upcoming = missionDAO.findUpcomingLaunches(6);
        List<Mission> allRecent = missionDAO.filter(null, null, null, null, null, "launch_date", false, 8, 0);

        Mission featured = !inProgress.isEmpty() ? inProgress.get(0)
                : (!upcoming.isEmpty() ? upcoming.get(0) : (!allRecent.isEmpty() ? allRecent.get(0) : null));
        Mission nextLaunch = upcoming.isEmpty() ? null : upcoming.get(0);

        List<Mission> activeList = !inProgress.isEmpty() ? inProgress : allRecent;
        if (activeList.size() < 5) {
            List<Mission> combined = new java.util.ArrayList<>(activeList);
            for (Mission m : upcoming) {
                if (combined.size() >= 6) break;
                if (!combined.contains(m)) combined.add(m);
            }
            activeList = combined;
        }

        return new DashboardSnapshot(
                total,
                active,
                completed,
                astronautDAO.countByStatus(AstronautStatus.AVAILABLE),
                astronautDAO.countAll(),
                spacecraftDAO.countByStatus(SpacecraftStatus.OPERATIONAL),
                spacecraftDAO.countAll(),
                logDAO.countBySeverity(Severity.CRITICAL),
                featured,
                nextLaunch,
                activeList,
                upcoming,
                logDAO.findRecent(12),
                byStatus,
                planetDAO.countByType()
        );
    }
}
