package com.nexthorizon;

import com.nexthorizon.util.ValidationUtil;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ValidationUtilTest {

    @Test
    void validatesEmailsAndHttpUrlsOnly() {
        assertTrue(ValidationUtil.isValidEmail("student@university.edu"));
        assertFalse(ValidationUtil.isValidEmail("not-an-email"));

        assertTrue(ValidationUtil.isValidHttpUrl("https://github.com/example/project"));
        assertTrue(ValidationUtil.isValidHttpUrl("http://localhost:8080/next-horizon"));
        assertFalse(ValidationUtil.isValidHttpUrl("javascript:alert(1)"));
        assertFalse(ValidationUtil.isValidHttpUrl("data:text/html,test"));
        assertFalse(ValidationUtil.isValidHttpUrl("ftp://example.com"));
    }

    @Test
    void validatesYearsEnumsPaginationAndSortAllowlist() {
        assertTrue(ValidationUtil.isValidGraduationYear(2026));
        assertFalse(ValidationUtil.isValidGraduationYear(1800));
        assertTrue(ValidationUtil.isValidEnum("applied", Set.of("APPLIED", "INTERVIEW")));
        assertFalse(ValidationUtil.isValidEnum("HACKED", Set.of("APPLIED", "INTERVIEW")));
        assertEquals(1, ValidationUtil.clampPage("-5"));
        assertEquals(50, ValidationUtil.clampPageSize("999", 10, 50));
        assertEquals("date", ValidationUtil.allowlistSort("DROP TABLE NH_USERS", Set.of("date", "status"), "date"));
    }
}
