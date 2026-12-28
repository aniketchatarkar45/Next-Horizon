package com.nexthorizon;

import com.nexthorizon.util.JdExtractorUtil;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JdExtractorUtilTest {

    @Test
    void matchesAliasesCaseInsensitivelyAndDeduplicates() {
        List<JdExtractorUtil.DictionaryEntry> dict = List.of(
            new JdExtractorUtil.DictionaryEntry(1, "Core Java", "Lang", "Core Java"),
            new JdExtractorUtil.DictionaryEntry(1, "Core Java", "Lang", "java"),
            new JdExtractorUtil.DictionaryEntry(2, "React.js", "UI", "react"),
            new JdExtractorUtil.DictionaryEntry(3, "Oracle SQL & PL/SQL", "DB", "oracle"),
            new JdExtractorUtil.DictionaryEntry(3, "Oracle SQL & PL/SQL", "DB", "pl/sql")
        );
        String jd = "We seek a JAVA engineer experienced with Java, React, Oracle, PL/SQL, and GraphQL microservices.";
        JdExtractorUtil.ExtractionResult result = JdExtractorUtil.extract(jd, dict);

        assertEquals("RULE_BASED_KEYWORD_DICTIONARY", result.method());
        assertEquals(3, result.matchedSkills().size());
        assertTrue(result.unrecognizedKeywords().contains("graphql"));
    }

    @Test
    void handlesEmptyInputGracefully() {
        JdExtractorUtil.ExtractionResult result = JdExtractorUtil.extract("   ", List.of());
        assertTrue(result.matchedSkills().isEmpty());
        assertTrue(result.unrecognizedKeywords().isEmpty());
    }
}
