-- =====================================================================
-- ORBIT — V3: Demonstration seed data (idempotent)
--
-- DATA PROVENANCE
--   * planets      : SCIENTIFIC REFERENCE values (approximate, rounded) based on
--                    NASA planetary fact sheets. Distances are approximate mean
--                    distances from Earth in kilometres.
--   * spacecrafts, astronauts, missions, mission_crews, mission_logs :
--                    FICTIONAL SIMULATION DATA. These are NOT real NASA or agency
--                    missions, people or vehicles.
--   * users        : demo accounts. Passwords are BCrypt hashes.
--                    admin / Orbit@2026  (forced password change on first login)
--                    operator / Operator@2026,  viewer / Viewer@2026
-- =====================================================================

-- ---------------------------------------------------------------- users
INSERT INTO users (username, password, full_name, email, role, is_active, must_change_password) VALUES
 ('admin',    '$2a$10$MOVsvDDQAbVFQ0xMvedSSOnk21rWzjdEwhSkf5ln2BbV0OBD28d92', 'Mission Administrator', 'admin@orbit.local',    'ADMIN',    TRUE, TRUE),
 ('operator', '$2a$10$IYmZC.oj.xm9WSM8PHNqIOcCzwZv2wqx1sV34r7nXVUDsrsJHBQn6', 'Jordan Reyes',          'operator@orbit.local', 'OPERATOR', TRUE, FALSE),
 ('viewer',   '$2a$10$d8es2J7RgfMBf04w.JlaiuMmfPs5NlyCoY8C9Ei0nq3xymjMZgKXm', 'Mei Lin',               'viewer@orbit.local',   'VIEWER',   TRUE, FALSE)
ON CONFLICT (username) DO NOTHING;

-- -------------------------------------------------------------- planets
INSERT INTO planets (planet_name, planet_type, distance_from_earth, gravity, diameter, atmosphere, description, exploration_status) VALUES
 ('Mercury', 'Terrestrial Planet', 155000000.00, 3.7000, 4879.00,
  'Exosphere: oxygen, sodium, hydrogen, helium, potassium',
  'Smallest planet and closest to the Sun. Heavily cratered surface with extreme temperature swings between day and night.', 'SURVEYED'),
 ('Venus', 'Terrestrial Planet', 170000000.00, 8.8700, 12104.00,
  'Dense CO2 (~96%) with nitrogen; sulfuric acid clouds',
  'Hottest planet in the Solar System due to a runaway greenhouse effect. Surface pressure about 92 times that of Earth.', 'SURVEYED'),
 ('Earth', 'Terrestrial Planet', 0.00, 9.8070, 12756.00,
  'Nitrogen (78%), oxygen (21%), argon, CO2',
  'Home world and origin point for every ORBIT mission. Used for low-orbit operations and training flights.', 'HOME'),
 ('Mars', 'Terrestrial Planet', 225000000.00, 3.7210, 6792.00,
  'Thin CO2 (~95%) with nitrogen and argon',
  'The Red Planet. Iron-oxide dust, ancient river valleys and the tallest volcano in the Solar System, Olympus Mons.', 'ACTIVE_EXPLORATION'),
 ('Jupiter', 'Gas Giant', 778500000.00, 24.7900, 142984.00,
  'Hydrogen (~90%) and helium',
  'Largest planet. Its Great Red Spot is a storm larger than Earth; host to 90+ known moons.', 'SURVEYED'),
 ('Saturn', 'Gas Giant', 1434000000.00, 10.4400, 120536.00,
  'Hydrogen (~96%) and helium',
  'Ringed gas giant with the most extensive ring system in the Solar System, made mostly of water ice.', 'SURVEYED'),
 ('Uranus', 'Ice Giant', 2871000000.00, 8.6900, 51118.00,
  'Hydrogen, helium and methane',
  'Ice giant that rotates on its side with an axial tilt of about 98 degrees.', 'FLYBY_ONLY'),
 ('Neptune', 'Ice Giant', 4495000000.00, 11.1500, 49528.00,
  'Hydrogen, helium and methane',
  'Most distant planet. Supersonic winds exceed 2,000 km/h — the fastest measured in the Solar System.', 'FLYBY_ONLY'),
 ('Moon', 'Moon', 384400.00, 1.6200, 3475.00,
  'Negligible exosphere',
  'Earth''s only natural satellite and the nearest proving ground for crewed deep-space operations.', 'ACTIVE_EXPLORATION'),
 ('Europa', 'Moon', 778500000.00, 1.3150, 3121.60,
  'Tenuous oxygen exosphere',
  'Icy moon of Jupiter believed to hide a global saltwater ocean beneath its frozen crust.', 'TARGETED'),
 ('Titan', 'Moon', 1434000000.00, 1.3520, 5149.50,
  'Dense nitrogen (~95%) with methane',
  'Saturn''s largest moon. The only moon with a thick atmosphere and surface lakes of liquid methane and ethane.', 'TARGETED'),
 ('Bennu', 'Asteroid', 168000000.00, NULL, 0.49,
  'None',
  'Carbon-rich near-Earth asteroid, roughly 490 m across. Surface gravity is microscopic (micro-g).', 'SAMPLED'),
 ('Sun', 'Star', 149600000.00, 274.0000, 1392700.00,
  'Hydrogen (~73%) and helium (~25%) plasma',
  'G-type main-sequence star at the centre of the Solar System. Observation target for heliophysics missions.', 'OBSERVED'),
 ('Proxima Centauri b', 'Exoplanet', 40140000000000.00, NULL, NULL,
  'Unknown',
  'Exoplanet orbiting in the habitable zone of Proxima Centauri, about 4.24 light-years away. Physical size is estimated, not measured.', 'REMOTE_STUDY')
ON CONFLICT (planet_name) DO NOTHING;

-- ---------------------------------------------------- spacecrafts (fictional)
INSERT INTO spacecrafts (spacecraft_name, model, manufacturer, capacity, fuel_capacity, launch_count, operational_status, description) VALUES
 ('Odyssey Explorer',   'DSX-7 Deep Space Transport',     'Helios Aerospace',          6, 185000.00,  4, 'OPERATIONAL',
  'Long-duration crewed transport with closed-loop life support rated for 1,200-day missions.'),
 ('Artemis Pathfinder', 'LTV-3 Lunar Transfer Vehicle',   'Selene Dynamics',           4,  62000.00,  9, 'OPERATIONAL',
  'Workhorse cislunar shuttle with reusable descent stage for surface sorties.'),
 ('Kepler Voyager',     'IPX-12 Interplanetary Cruiser',  'Orbital Forge Industries',  8, 240000.00,  2, 'OPERATIONAL',
  'Nuclear-electric interplanetary cruiser with rotating habitat ring.'),
 ('Horizon Sentinel',   'OSV-2 Observation Vessel',       'Aurora Systems',            0,  15000.00,  1, 'OPERATIONAL',
  'Uncrewed heliophysics and atmospheric observation platform with a 12-instrument payload.'),
 ('Tempest Hauler',     'HCX-9 Heavy Cargo Carrier',      'Helios Aerospace',          3, 320000.00,  6, 'MAINTENANCE',
  'Heavy cargo carrier currently undergoing engine refurbishment.'),
 ('Nova Frontier',      'NGX-1 Next-Gen Explorer',        'Selene Dynamics',           7, 210000.00,  0, 'IN_DEVELOPMENT',
  'Next-generation explorer in final integration testing.'),
 ('Pioneer Legacy',     'DSX-4 Deep Space Transport',     'Helios Aerospace',          5, 150000.00, 14, 'RETIRED',
  'Predecessor of the DSX-7 class. Retired after 14 flights.')
ON CONFLICT (spacecraft_name) DO NOTHING;

-- ----------------------------------------------------- astronauts (fictional)
INSERT INTO astronauts (full_name, nationality, gender, date_of_birth, specialization, experience_years, medical_status, status)
SELECT v.* FROM (VALUES
 ('Elena Vasquez',   'Spain',   'Female', DATE '1986-03-14', 'Mission Commander',   14, 'FIT',        'ON_MISSION'),
 ('Kenji Takahara',  'Japan',   'Male',   DATE '1984-11-02', 'Flight Engineer',     16, 'FIT',        'ON_MISSION'),
 ('Amara Okafor',    'Nigeria', 'Female', DATE '1990-07-21', 'Exobiologist',         9, 'FIT',        'ON_MISSION'),
 ('Lukas Brandt',    'Germany', 'Male',   DATE '1988-01-30', 'Pilot',               11, 'FIT',        'AVAILABLE'),
 ('Priya Raman',     'India',   'Female', DATE '1991-05-09', 'Planetary Geologist',  7, 'FIT',        'AVAILABLE'),
 ('Marcus Hale',     'United States', 'Male', DATE '1982-09-17', 'Mission Commander', 19, 'FIT',     'AVAILABLE'),
 ('Sofia Lindqvist', 'Sweden',  'Female', DATE '1993-12-03', 'Medical Officer',      6, 'FIT',        'AVAILABLE'),
 ('Rafael Moreau',   'France',  'Male',   DATE '1987-04-25', 'Systems Engineer',    12, 'MONITORING', 'TRAINING'),
 ('Aiko Sato',       'Japan',   'Female', DATE '1995-08-11', 'Astrophysicist',       4, 'FIT',        'AVAILABLE'),
 ('Dmitri Volkov',   'Russia',  'Male',   DATE '1980-02-14', 'Pilot',               22, 'FIT',        'AVAILABLE'),
 ('Nadia Haddad',    'Jordan',  'Female', DATE '1989-10-19', 'Robotics Specialist', 10, 'FIT',        'AVAILABLE'),
 ('Tomas Ribeiro',   'Brazil',  'Male',   DATE '1985-06-06', 'Flight Engineer',     15, 'UNFIT',      'MEDICAL_LEAVE')
) AS v(full_name, nationality, gender, date_of_birth, specialization, experience_years, medical_status, status)
WHERE NOT EXISTS (SELECT 1 FROM astronauts a WHERE a.full_name = v.full_name);

-- ------------------------------------------------------- missions (fictional)
INSERT INTO missions (mission_code, mission_name, spacecraft_id, planet_id, created_by, mission_type,
                      launch_date, return_date, mission_status, priority, objectives, budget)
SELECT v.code, v.name,
       (SELECT spacecraft_id FROM spacecrafts WHERE spacecraft_name = v.craft),
       (SELECT planet_id FROM planets WHERE planet_name = v.planet),
       (SELECT user_id FROM users WHERE username = 'admin'),
       v.mtype, v.launch, v.ret, v.status, v.priority, v.objectives, v.budget
FROM (VALUES
 ('ARES-01', 'Mars Exploration', 'Kepler Voyager', 'Mars', 'Crewed Exploration', DATE '2026-09-14', DATE '2027-11-30', 'IN_PROGRESS', 'CRITICAL',
  'Establish a 60-day surface outpost in Jezero Crater, collect subsurface core samples and test in-situ oxygen production.', 4200000000.00),
 ('LUNA-02', 'Lunar Research', 'Artemis Pathfinder', 'Moon', 'Research', DATE '2027-01-18', DATE '2027-02-20', 'READY', 'HIGH',
  'Deploy a seismic network at the lunar south pole and survey permanently shadowed craters for water ice.', 860000000.00),
 ('TITAN-01', 'Deep Space Survey', 'Odyssey Explorer', 'Titan', 'Survey', DATE '2027-06-01', DATE '2030-03-15', 'PREPARATION', 'HIGH',
  'Orbital radar mapping of Titan methane seas and deployment of an atmospheric drone.', 6100000000.00),
 ('EUROPA-03', 'Ice Surface Analysis', 'Odyssey Explorer', 'Europa', 'Scientific Survey', DATE '2031-04-10', DATE '2034-01-01', 'PLANNED', 'MEDIUM',
  'Characterise ice-shell thickness and search for plume activity using penetrating radar.', 5300000000.00),
 ('SOLARIS-05', 'Solar Observation', 'Horizon Sentinel', 'Sun', 'Observation', DATE '2026-10-02', DATE '2027-04-02', 'IN_PROGRESS', 'MEDIUM',
  'Continuous coronal imaging and solar-wind sampling from a heliocentric halo orbit (uncrewed).', 410000000.00),
 ('ARES-00', 'Mars Orbital Reconnaissance', 'Pioneer Legacy', 'Mars', 'Reconnaissance', DATE '2024-03-05', DATE '2025-01-20', 'COMPLETED', 'HIGH',
  'High-resolution orbital survey of candidate landing sites for ARES-01.', 2300000000.00),
 ('LUNA-01', 'Lunar Gateway Logistics', 'Artemis Pathfinder', 'Moon', 'Logistics', DATE '2025-05-12', DATE '2025-06-02', 'COMPLETED', 'MEDIUM',
  'Deliver habitat modules and consumables to lunar orbit staging point.', 540000000.00),
 ('HERMES-02', 'Mercury Thermal Mapping', 'Pioneer Legacy', 'Mercury', 'Survey', DATE '2025-08-01', DATE '2026-02-10', 'FAILED', 'HIGH',
  'Thermal mapping of the Mercurian terminator. Aborted after a radiator coolant loop failure.', 1200000000.00),
 ('ZEPHYR-01', 'Venus Atmospheric Probe', 'Horizon Sentinel', 'Venus', 'Atmospheric Study', DATE '2027-09-20', DATE '2028-02-01', 'PLANNED', 'LOW',
  'Release a balloon probe into the Venusian cloud deck at 55 km altitude (uncrewed).', 380000000.00),
 ('JOVE-04', 'Jovian Magnetosphere Study', 'Kepler Voyager', 'Jupiter', 'Scientific Survey', DATE '2029-02-01', DATE '2031-01-30', 'PLANNED', 'MEDIUM',
  'Map the Jovian magnetosphere and radiation belts ahead of crewed outer-planet operations.', 3900000000.00),
 ('ODIN-01', 'Bennu Sample Return II', 'Tempest Hauler', 'Bennu', 'Sample Return', DATE '2026-03-01', DATE '2026-07-15', 'CANCELLED', 'LOW',
  'Follow-up regolith collection. Cancelled when the carrier entered unscheduled maintenance.', 690000000.00),
 ('POSEIDON-01', 'Neptune Flyby Concept', NULL, 'Neptune', 'Flyby', DATE '2033-01-01', DATE '2045-01-01', 'PLANNED', 'LOW',
  'Concept study for a high-speed flyby of Neptune and Triton. Spacecraft not yet assigned.', 2500000000.00)
) AS v(code, name, craft, planet, mtype, launch, ret, status, priority, objectives, budget)
ON CONFLICT (mission_code) DO NOTHING;

-- -------------------------------------------------- mission_crews (fictional)
INSERT INTO mission_crews (mission_id, astronaut_id, crew_role, assigned_at)
SELECT m.mission_id, a.astronaut_id, v.role, v.assigned
FROM (VALUES
 ('ARES-01',   'Elena Vasquez',   'Commander',          TIMESTAMP '2026-02-01 09:00'),
 ('ARES-01',   'Kenji Takahara',  'Flight Engineer',    TIMESTAMP '2026-02-01 09:05'),
 ('ARES-01',   'Amara Okafor',    'Science Officer',    TIMESTAMP '2026-02-01 09:10'),
 ('LUNA-02',   'Lukas Brandt',    'Pilot',              TIMESTAMP '2026-08-11 14:00'),
 ('LUNA-02',   'Priya Raman',     'Mission Specialist', TIMESTAMP '2026-08-11 14:05'),
 ('TITAN-01',  'Marcus Hale',     'Commander',          TIMESTAMP '2026-10-20 10:00'),
 ('TITAN-01',  'Sofia Lindqvist', 'Medical Officer',    TIMESTAMP '2026-10-20 10:05'),
 ('TITAN-01',  'Nadia Haddad',    'Mission Specialist', TIMESTAMP '2026-10-20 10:10'),
 ('EUROPA-03', 'Dmitri Volkov',   'Pilot',              TIMESTAMP '2026-11-02 11:00'),
 ('EUROPA-03', 'Aiko Sato',       'Science Officer',    TIMESTAMP '2026-11-02 11:05'),
 ('ARES-00',   'Marcus Hale',     'Commander',          TIMESTAMP '2023-10-01 08:00'),
 ('ARES-00',   'Dmitri Volkov',   'Pilot',              TIMESTAMP '2023-10-01 08:05'),
 ('ARES-00',   'Kenji Takahara',  'Flight Engineer',    TIMESTAMP '2023-10-01 08:10'),
 ('LUNA-01',   'Elena Vasquez',   'Commander',          TIMESTAMP '2025-01-15 09:00'),
 ('LUNA-01',   'Lukas Brandt',    'Pilot',              TIMESTAMP '2025-01-15 09:05'),
 ('HERMES-02', 'Rafael Moreau',   'Flight Engineer',    TIMESTAMP '2025-03-03 13:00'),
 ('HERMES-02', 'Tomas Ribeiro',   'Mission Specialist', TIMESTAMP '2025-03-03 13:05'),
 ('JOVE-04',   'Priya Raman',     'Science Officer',    TIMESTAMP '2026-11-20 16:00'),
 ('JOVE-04',   'Lukas Brandt',    'Pilot',              TIMESTAMP '2026-11-20 16:05')
) AS v(code, astronaut, role, assigned)
JOIN missions m   ON m.mission_code = v.code
JOIN astronauts a ON a.full_name    = v.astronaut
ON CONFLICT (mission_id, astronaut_id) DO NOTHING;

-- --------------------------------------------------- mission_logs (fictional)
INSERT INTO mission_logs (mission_id, created_by, log_date, log_type, severity, title, description)
SELECT m.mission_id, u.user_id, v.ts, v.ltype, v.sev, v.title, v.descr
FROM (VALUES
 ('ARES-01', 'operator', TIMESTAMP '2026-09-14 06:42', 'LAUNCH',      'SUCCESS',  'Launch successful',             'Kepler Voyager cleared the tower at T+00:00:04. All stages nominal.'),
 ('ARES-01', 'operator', TIMESTAMP '2026-09-15 11:20', 'NAVIGATION',  'INFO',     'Trans-Mars injection complete', 'Burn duration 18m 22s. Delta-v within 0.3% of plan.'),
 ('ARES-01', 'operator', TIMESTAMP '2026-10-03 02:15', 'SYSTEMS',     'WARNING',  'Habitat ring vibration',        'Minor resonance detected at 2.1 rpm. Rotation reduced to 1.9 rpm pending analysis.'),
 ('ARES-01', 'operator', TIMESTAMP '2026-11-10 18:05', 'COMMS',       'INFO',     'High-gain antenna realigned',   'Signal margin restored to 6.2 dB after scheduled realignment.'),
 ('ARES-01', 'operator', TIMESTAMP '2026-12-01 09:30', 'SYSTEMS',     'CRITICAL', 'Radiation storm alert',         'Solar particle event forecast. Crew sheltering in storm cellar for an estimated 14 hours.'),
 ('ARES-01', 'operator', TIMESTAMP '2026-12-06 21:40', 'CREW',        'INFO',     'Crew health check',             'All three crew members report nominal vitals. Exercise protocol compliance 100%.'),
 ('LUNA-02', 'operator', TIMESTAMP '2026-11-28 10:00', 'PREPARATION', 'SUCCESS',  'Flight readiness review passed','Vehicle and crew certified ready for launch window opening 2027-01-18.'),
 ('LUNA-02', 'operator', TIMESTAMP '2026-12-04 15:12', 'PAYLOAD',     'INFO',     'Seismometers integrated',       'Four seismic stations installed in the descent stage payload bay.'),
 ('TITAN-01','operator', TIMESTAMP '2026-10-22 08:45', 'PREPARATION', 'INFO',     'Crew training phase 2',         'Cold-environment EVA training underway at the analogue facility.'),
 ('TITAN-01','operator', TIMESTAMP '2026-11-30 13:30', 'SYSTEMS',     'WARNING',  'Life support test anomaly',     'CO2 scrubber efficiency at 91% during the 30-day closed-loop test. Root cause investigation open.'),
 ('SOLARIS-05','operator',TIMESTAMP '2026-10-02 04:00', 'LAUNCH',     'SUCCESS',  'Probe deployed',                'Horizon Sentinel separated from carrier and deployed solar shield.'),
 ('SOLARIS-05','operator',TIMESTAMP '2026-11-18 07:22', 'SCIENCE',    'INFO',     'First coronal images received', 'Coronagraph returned 1,240 frames at 4K resolution.'),
 ('SOLARIS-05','operator',TIMESTAMP '2026-12-05 12:10', 'SYSTEMS',    'WARNING',  'Thermal shield temperature high','Shield front face at 1,010 °C, within limits but trending upward.'),
 ('ARES-00', 'admin',    TIMESTAMP '2024-03-05 05:10', 'LAUNCH',      'SUCCESS',  'Launch successful',             'Pioneer Legacy launched on its 13th flight.'),
 ('ARES-00', 'admin',    TIMESTAMP '2024-09-12 16:00', 'SCIENCE',     'SUCCESS',  'Landing site survey complete',  'Jezero Crater selected as primary ARES-01 landing site.'),
 ('ARES-00', 'admin',    TIMESTAMP '2025-01-20 19:55', 'RECOVERY',    'SUCCESS',  'Crew recovered',                'Capsule splashdown in the Pacific. Crew in good health.'),
 ('LUNA-01', 'admin',    TIMESTAMP '2025-05-12 07:30', 'LAUNCH',      'SUCCESS',  'Launch successful',             'Artemis Pathfinder on 7th flight carrying 3 habitat modules.'),
 ('LUNA-01', 'admin',    TIMESTAMP '2025-06-02 14:15', 'RECOVERY',    'SUCCESS',  'Mission complete',              'All modules delivered. Vehicle returned for refurbishment.'),
 ('HERMES-02','admin',   TIMESTAMP '2025-11-03 03:40', 'SYSTEMS',     'CRITICAL', 'Coolant loop failure',          'Primary radiator loop pressure dropped to zero. Switched to backup loop.'),
 ('HERMES-02','admin',   TIMESTAMP '2025-11-04 09:00', 'DECISION',    'CRITICAL', 'Mission abort declared',        'Flight director declared abort. Free-return trajectory initiated.'),
 ('HERMES-02','admin',   TIMESTAMP '2026-02-10 22:30', 'RECOVERY',    'WARNING',  'Crew recovered after abort',    'Crew recovered safely. Mission classified as FAILED.'),
 ('ODIN-01', 'admin',    TIMESTAMP '2026-01-20 10:00', 'DECISION',    'WARNING',  'Mission cancelled',             'Tempest Hauler entered unscheduled engine maintenance. Mission cancelled.'),
 ('JOVE-04', 'operator', TIMESTAMP '2026-11-20 16:30', 'PLANNING',    'INFO',     'Crew nominated',                'Initial crew nominated for the Jovian magnetosphere study.')
) AS v(code, username, ts, ltype, sev, title, descr)
JOIN missions m ON m.mission_code = v.code
LEFT JOIN users u ON u.username = v.username
WHERE NOT EXISTS (
    SELECT 1 FROM mission_logs l WHERE l.mission_id = m.mission_id AND l.title = v.title
);
