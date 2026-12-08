package com.orbit;

import com.orbit.model.Astronaut;
import com.orbit.model.Mission;
import com.orbit.model.MissionCrew;
import com.orbit.model.MissionLog;
import com.orbit.model.Planet;
import com.orbit.model.Role;
import com.orbit.model.Severity;
import com.orbit.model.Spacecraft;
import com.orbit.model.User;
import com.orbit.util.ValidationUtil;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ModelValidationTest {

    @Test
    void missionRejectsReturnBeforeLaunchAndBadCode() {
        Mission m = new Mission();
        m.setMissionCode("bad code!");
        m.setMissionName("Test Mission");
        m.setPlanetId(1);
        m.setLaunchDate(LocalDate.of(2027, 5, 10));
        m.setReturnDate(LocalDate.of(2027, 5, 1));
        m.setBudget(BigDecimal.valueOf(-100));

        var errors = m.validate();
        assertTrue(errors.stream().anyMatch(e -> e.contains("Mission code")));
        assertTrue(errors.stream().anyMatch(e -> e.contains("Return date")));
        assertTrue(errors.stream().anyMatch(e -> e.contains("Budget")));
    }

    @Test
    void astronautRejectsUnderageAndNegativeExperience() {
        Astronaut a = new Astronaut();
        a.setFullName("Junior Cadet");
        a.setDateOfBirth(LocalDate.now().minusYears(15));
        a.setExperienceYears(-2);

        var errors = a.validate();
        assertTrue(errors.stream().anyMatch(e -> e.contains("18 years")));
        assertTrue(errors.stream().anyMatch(e -> e.contains("Experience")));
    }

    @Test
    void spacecraftRejectsNegativeCapacityAndFuel() {
        Spacecraft s = new Spacecraft();
        s.setSpacecraftName("Test Vessel");
        s.setCapacity(-1);
        s.setFuelCapacity(BigDecimal.valueOf(-5));
        s.setLaunchCount(-3);

        var errors = s.validate();
        assertEquals(3, errors.size());
    }

    @Test
    void planetAndCrewAndLogAndUserValidation() {
        Planet p = new Planet();
        p.setPlanetName("Kepler-22b");
        p.setGravity(BigDecimal.valueOf(9.8));
        assertTrue(p.validate().isEmpty());

        MissionCrew mc = new MissionCrew();
        assertFalse(mc.validate().isEmpty());

        MissionLog ml = new MissionLog();
        ml.setMissionId(1);
        ml.setLogType("SYSTEMS");
        ml.setSeverity(Severity.INFO);
        ml.setTitle("Check");
        ml.setDescription("Nominal");
        assertTrue(ml.validate().isEmpty());

        User u = new User();
        u.setUsername("ab");
        u.setFullName("");
        u.setEmail("not-an-email");
        u.setRole(Role.VIEWER);
        assertEquals(3, u.validate().size());

        assertTrue(ValidationUtil.isStrongPassword("Orbit@2026"));
        assertFalse(ValidationUtil.isStrongPassword("weakpass"));
    }
}
