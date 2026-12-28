package com.nexthorizon;

import com.nexthorizon.util.PasswordUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordUtilTest {

    @Test
    void hashesAndVerifiesPasswordsSafely() {
        String plain = "Horizon#2026";
        String hashed = PasswordUtil.hash(plain);
        assertNotEquals(plain, hashed);
        assertTrue(hashed.startsWith("$2a$") || hashed.startsWith("$2b$"));
        assertTrue(PasswordUtil.verify(plain, hashed));
        assertFalse(PasswordUtil.verify("Wrong#2026", hashed));
    }

    @Test
    void enforcesStrongPasswordPolicy() {
        assertTrue(PasswordUtil.isStrong("StrongPass#1"));
        assertFalse(PasswordUtil.isStrong("weak"));
        assertFalse(PasswordUtil.isStrong("nouppercase1!"));
        assertFalse(PasswordUtil.isStrong("NoSpecialChar1"));
    }
}
