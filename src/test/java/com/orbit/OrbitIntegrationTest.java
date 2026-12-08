package com.orbit;

import com.orbit.config.DatabaseConfig;
import com.orbit.db.Database;
import com.orbit.db.MigrationRunner;
import com.orbit.exception.AuthorizationException;
import com.orbit.exception.BusinessRuleException;
import com.orbit.model.Astronaut;
import com.orbit.model.AstronautStatus;
import com.orbit.model.MedicalStatus;
import com.orbit.model.Mission;
import com.orbit.model.MissionCrew;
import com.orbit.model.MissionLog;
import com.orbit.model.MissionStatus;
import com.orbit.model.Planet;
import com.orbit.model.Priority;
import com.orbit.model.Role;
import com.orbit.model.Severity;
import com.orbit.model.Spacecraft;
import com.orbit.model.SpacecraftStatus;
import com.orbit.model.User;
import com.orbit.service.ServiceRegistry;
import com.orbit.session.UserSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * PostgreSQL integration tests running exclusively against a dedicated test database
 * ({@code orbit_mission_control_test}). Never touches the main application database.
 */
class OrbitIntegrationTest {

    private static Database db;
    private static ServiceRegistry services;

    @BeforeAll
    static void setupDatabase() {
        String url = System.getenv().getOrDefault("ORBIT_TEST_DB_URL",
                "jdbc:postgresql://localhost:5432/orbit_mission_control_test");
        String user = System.getenv().getOrDefault("ORBIT_TEST_DB_USERNAME",
                System.getenv().getOrDefault("ORBIT_DB_USERNAME", "orbit"));
        String pass = System.getenv().getOrDefault("ORBIT_TEST_DB_PASSWORD",
                System.getenv().getOrDefault("ORBIT_DB_PASSWORD", "orbit_dev_pw"));

        DatabaseConfig cfg = new DatabaseConfig(url, user, pass, 3);
        assertTrue(cfg.databaseName().endsWith("_test"),
                "Safety guard: integration tests must only run against a *_test database");

        db = new Database(cfg);
        try {
            db.ping();
        } catch (Exception e) {
            Assumptions.assumeTrue(false, "PostgreSQL test database unavailable: " + e.getMessage());
        }
        services = new ServiceRegistry(db);
    }

    @BeforeEach
    void resetSchema() throws Exception {
        try (Connection c = db.openConnection(); Statement st = c.createStatement()) {
            st.execute("DROP SCHEMA public CASCADE; CREATE SCHEMA public;");
        }
        int applied = new MigrationRunner(db).migrate();
        assertEquals(3, applied);
        // Verify idempotency
        assertEquals(0, new MigrationRunner(db).migrate());
        UserSession.clear();
    }

    @AfterEach
    void cleanupSession() {
        UserSession.clear();
    }

    @Test
    void authenticationAndRbacAndLastAdminProtection() {
        assertThrows(BusinessRuleException.class, () -> services.auth().login("admin", "WrongPass!"));

        // Viewer is read-only
        User viewer = services.auth().login("viewer", "Viewer@2026");
        assertEquals(Role.VIEWER, viewer.getRole());
        Planet p = new Planet();
        p.setPlanetName("Pluto");
        assertThrows(AuthorizationException.class, () -> services.planets().create(p));
        assertThrows(AuthorizationException.class, () -> services.auth().searchUsers(null, null));

        // Admin has full access and cannot deactivate the only active admin
        User admin = services.auth().login("admin", "Orbit@2026");
        assertEquals(Role.ADMIN, admin.getRole());
        assertThrows(BusinessRuleException.class, () -> services.auth().setUserActive(admin.getUserId(), false));

        // Create a second admin, then deactivating works
        User admin2 = new User();
        admin2.setUsername("admin2");
        admin2.setFullName("Second Admin");
        admin2.setEmail("admin2@orbit.local");
        admin2.setRole(Role.ADMIN);
        admin2 = services.auth().createUser(admin2, "Strong@2026");
        assertTrue(admin2.getUserId() > 0);
        services.auth().setUserActive(admin2.getUserId(), false);
        assertFalse(services.userDAO().findById(admin2.getUserId()).orElseThrow().isActive());
    }

    @Test
    void missionBusinessRulesAndTransactionalStatusTransitions() {
        services.auth().login("operator", "Operator@2026");

        Planet mars = services.planetDAO().findByName("Mars").orElseThrow();
        Spacecraft maintenanceCraft = services.spacecraft().findAll().stream()
                .filter(s -> s.getOperationalStatus() == SpacecraftStatus.MAINTENANCE).findFirst().orElseThrow();
        Spacecraft operationalCraft = services.spacecraft().findAll().stream()
                .filter(s -> s.getSpacecraftName().equals("Artemis Pathfinder")).findFirst().orElseThrow();

        // Non-operational spacecraft blocked
        Mission badCraft = new Mission();
        badCraft.setMissionCode("TEST-01");
        badCraft.setMissionName("Maintenance Test");
        badCraft.setPlanetId(mars.getPlanetId());
        badCraft.setSpacecraftId(maintenanceCraft.getSpacecraftId());
        assertThrows(BusinessRuleException.class, () -> services.missions().createMission(badCraft));

        // Duplicate mission code blocked
        Mission dup = new Mission();
        dup.setMissionCode("ARES-01");
        dup.setMissionName("Duplicate");
        dup.setPlanetId(mars.getPlanetId());
        assertThrows(BusinessRuleException.class, () -> services.missions().createMission(dup));

        // Create valid mission
        Mission m = new Mission();
        m.setMissionCode("TEST-02");
        m.setMissionName("Mars Polar Survey");
        m.setPlanetId(mars.getPlanetId());
        m.setSpacecraftId(operationalCraft.getSpacecraftId());
        m.setMissionType("Survey");
        m.setPriority(Priority.HIGH);
        m.setLaunchDate(LocalDate.of(2028, 3, 1));
        m.setReturnDate(LocalDate.of(2028, 9, 1));
        m.setBudget(new BigDecimal("950000000"));
        m = services.missions().createMission(m);
        assertTrue(m.getMissionId() > 0);
        assertEquals(1, services.missions().logsForMission(m.getMissionId()).size());

        // Assign an available astronaut
        Astronaut avail = services.astronauts().filter(null, AstronautStatus.AVAILABLE).get(0);
        MissionCrew mc = services.missions().assignCrew(m.getMissionId(), avail.getAstronautId(), "Commander");
        assertTrue(mc.getCrewId() > 0);

        // Duplicate assignment blocked
        long mId = m.getMissionId();
        assertThrows(BusinessRuleException.class,
                () -> services.missions().assignCrew(mId, avail.getAstronautId(), "Pilot"));

        // Overlapping active mission blocked
        Mission overlap = new Mission();
        overlap.setMissionCode("TEST-03");
        overlap.setMissionName("Overlapping Flight");
        overlap.setPlanetId(mars.getPlanetId());
        overlap.setSpacecraftId(operationalCraft.getSpacecraftId());
        overlap.setLaunchDate(LocalDate.of(2028, 5, 1));
        overlap.setReturnDate(LocalDate.of(2028, 10, 1));
        overlap = services.missions().createMission(overlap);
        long ovId = overlap.getMissionId();
        assertThrows(BusinessRuleException.class,
                () -> services.missions().assignCrew(ovId, avail.getAstronautId(), "Commander"));

        // Non-available astronaut blocked
        Astronaut onLeave = services.astronauts().filter(null, AstronautStatus.MEDICAL_LEAVE).get(0);
        assertThrows(BusinessRuleException.class,
                () -> services.missions().assignCrew(mId, onLeave.getAstronautId(), "Engineer"));

        // Transactional status progression: PLANNED -> PREPARATION -> READY -> IN_PROGRESS -> COMPLETED
        int launchesBefore = services.spacecraftDAO().findById(operationalCraft.getSpacecraftId()).orElseThrow().getLaunchCount();
        services.missions().changeMissionStatus(mId, MissionStatus.PREPARATION);
        services.missions().changeMissionStatus(mId, MissionStatus.READY);
        services.missions().changeMissionStatus(mId, MissionStatus.IN_PROGRESS);

        assertEquals(launchesBefore + 1,
                services.spacecraftDAO().findById(operationalCraft.getSpacecraftId()).orElseThrow().getLaunchCount());
        assertEquals(AstronautStatus.ON_MISSION,
                services.astronautDAO().findById(avail.getAstronautId()).orElseThrow().getStatus());

        // In-progress mission cannot be deleted
        assertThrows(BusinessRuleException.class, () -> services.missions().deleteMission(mId));

        // Completing restores astronaut to AVAILABLE and blocks further crew assignments
        services.missions().changeMissionStatus(mId, MissionStatus.COMPLETED);
        assertEquals(AstronautStatus.AVAILABLE,
                services.astronautDAO().findById(avail.getAstronautId()).orElseThrow().getStatus());
        Astronaut another = services.astronauts().filter(null, AstronautStatus.AVAILABLE).get(1);
        assertThrows(BusinessRuleException.class,
                () -> services.missions().assignCrew(mId, another.getAstronautId(), "Pilot"));
    }

    @Test
    void spacecraftCapacityLimitEnforced() {
        services.auth().login("operator", "Operator@2026");

        Spacecraft tiny = new Spacecraft();
        tiny.setSpacecraftName("Mini Pod");
        tiny.setModel("MP-1");
        tiny.setCapacity(1);
        tiny.setOperationalStatus(SpacecraftStatus.OPERATIONAL);
        tiny = services.spacecraft().create(tiny);

        Planet moon = services.planetDAO().findByName("Moon").orElseThrow();
        Mission m = new Mission();
        m.setMissionCode("CAP-01");
        m.setMissionName("Solo Lunar Hop");
        m.setPlanetId(moon.getPlanetId());
        m.setSpacecraftId(tiny.getSpacecraftId());
        m.setLaunchDate(LocalDate.of(2035, 1, 1));
        m.setReturnDate(LocalDate.of(2035, 1, 15));
        m = services.missions().createMission(m);

        var avail = services.astronauts().filter(null, AstronautStatus.AVAILABLE);
        services.missions().assignCrew(m.getMissionId(), avail.get(0).getAstronautId(), "Pilot");
        long mId = m.getMissionId();
        assertThrows(BusinessRuleException.class,
                () -> services.missions().assignCrew(mId, avail.get(1).getAstronautId(), "Specialist"));
    }

    @Test
    void dashboardReportsAndCsvExports(@TempDir Path tmp) throws Exception {
        services.auth().login("admin", "Orbit@2026");

        var snap = services.dashboard().loadSnapshot();
        assertEquals(12, snap.totalMissions());
        assertNotNull(snap.featuredMission());
        assertNotNull(snap.nextLaunch());
        assertTrue(snap.criticalAlerts() >= 1);

        var summary = services.reports().buildSummary();
        assertEquals(12, summary.totalMissions());
        assertTrue(summary.completionRatePercent() > 0);

        Path mCsv = tmp.resolve("missions.csv");
        Path lCsv = tmp.resolve("logs.csv");
        Path aCsv = tmp.resolve("astronauts.csv");
        services.reports().exportMissionsCsv(mCsv);
        services.reports().exportLogsCsv(lCsv);
        services.reports().exportAstronautsCsv(aCsv);

        assertTrue(Files.readString(mCsv).contains("ARES-01"));
        assertTrue(Files.readString(lCsv).contains("Radiation storm alert"));
        assertTrue(Files.readString(aCsv).contains("Elena Vasquez"));

        // Mission log creation & FK relationship
        MissionLog log = new MissionLog();
        log.setMissionId(snap.featuredMission().getMissionId());
        log.setLogType("COMMS");
        log.setSeverity(Severity.INFO);
        log.setTitle("Integration test ping");
        log.setDescription("Verified telemetry downlink.");
        MissionLog saved = services.missions().createLog(log);
        assertTrue(saved.getLogId() > 0);

        // Astronaut CRUD & FK deletion guard
        Astronaut fresh = new Astronaut();
        fresh.setFullName("Test Astronaut");
        fresh.setNationality("Canada");
        fresh.setDateOfBirth(LocalDate.of(1992, 6, 15));
        fresh.setSpecialization("Pilot");
        fresh.setExperienceYears(5);
        fresh.setMedicalStatus(MedicalStatus.FIT);
        fresh.setStatus(AstronautStatus.AVAILABLE);
        fresh = services.astronauts().create(fresh);
        services.astronauts().delete(fresh.getAstronautId());
        assertTrue(services.astronautDAO().findById(fresh.getAstronautId()).isEmpty());
    }
}
