package com.orbit;

import com.orbit.util.PasswordUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordUtilTest {

    @Test
    void hashesAndVerifiesPasswords() {
        String hash = PasswordUtil.hash("Orbit@2026");
        assertNotEquals("Orbit@2026", hash);
        assertTrue(hash.startsWith("$2a$"));
        assertTrue(PasswordUtil.verify("Orbit@2026", hash));
        assertFalse(PasswordUtil.verify("Wrong@2026", hash));
        assertFalse(PasswordUtil.verify("Orbit@2026", "not-a-hash"));
    }
}
