package com.nexthorizon.util;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic rule-based Job Description Skill Extractor (Module 12).
 * Uses case-insensitive normalization, skill dictionary + aliases,
 * word-boundary phrase matching, deduplication, and unrecognized keyword capture.
 * Does NOT claim semantic AI or LLM analysis.
 */
public final class JdExtractorUtil {
    private static final Set<String> STOP_WORDS = Set.of(
        "and", "the", "for", "with", "that", "this", "from", "will", "have", "your",
        "our", "are", "you", "who", "role", "team", "work", "years", "year", "experience",
        "strong", "good", "skills", "skill", "ability", "required", "preferred", "plus",
        "about", "into", "using", "build", "building", "develop", "developing", "design",
        "degree", "computer", "science", "software", "engineer", "developer", "engineering",
        "we", "seeking", "looking", "candidate", "must", "should", "can", "all", "more",
        "such", "like", "other", "through", "across", "within", "including", "knowledge",
        "understanding", "hands", "excellent", "communication", "problem", "solving"
    );

    private JdExtractorUtil() {
    }

    public record DictionaryEntry(long skillId, String skillName, String categoryName, String term) {
    }

    public record MatchedSkill(long skillId, String skillName, String categoryName, List<String> matchedTerms) {
    }

    public record ExtractionResult(List<MatchedSkill> matchedSkills, List<String> unrecognizedKeywords, String method) {
    }

    public static String normalize(String raw) {
        if (raw == null) return "";
        String lower = raw.toLowerCase(Locale.ROOT);
        lower = lower.replaceAll("[\\r\\n\\t]+", " ");
        lower = lower.replaceAll("[,;:()\\[\\]{}\"']", " ");
        return lower.replaceAll("\\s{2,}", " ").trim();
    }

    public static ExtractionResult extract(String rawJobDescription, List<DictionaryEntry> dictionary) {
        String normalized = normalize(rawJobDescription);
        if (normalized.isEmpty()) {
            return new ExtractionResult(List.of(), List.of(), "RULE_BASED_KEYWORD_DICTIONARY");
        }

        // Longest term first so "oracle sql" or "bootstrap 5" match accurately
        List<DictionaryEntry> sorted = new ArrayList<>(dictionary);
        sorted.sort(Comparator.comparingInt((DictionaryEntry d) -> d.term().length()).reversed());

        Map<Long, MatchedSkill> matchedBySkillId = new LinkedHashMap<>();
        Set<String> matchedTokens = new HashSet<>();

        for (DictionaryEntry entry : sorted) {
            String term = normalize(entry.term());
            if (term.isEmpty()) continue;

            Pattern p = Pattern.compile("(?<![a-z0-9+.#/-])" + Pattern.quote(term) + "(?![a-z0-9+.#/-])");
            Matcher m = p.matcher(normalized);
            if (m.find()) {
                MatchedSkill existing = matchedBySkillId.get(entry.skillId());
                if (existing == null) {
                    List<String> terms = new ArrayList<>();
                    terms.add(term);
                    matchedBySkillId.put(entry.skillId(),
                        new MatchedSkill(entry.skillId(), entry.skillName(), entry.categoryName(), terms));
                } else if (!existing.matchedTerms().contains(term)) {
                    existing.matchedTerms().add(term);
                }
                for (String part : term.split("\\s+")) {
                    matchedTokens.add(part);
                }
            }
        }

        // Collect potential unrecognized technical keywords (deduplicated, bounded)
        Set<String> unrecognized = new LinkedHashSet<>();
        for (String token : normalized.split("\\s+")) {
            String cleaned = token.replaceAll("^[.\\-]+|[.\\-]+$", "");
            if (cleaned.length() < 3 || cleaned.length() > 28) continue;
            if (STOP_WORDS.contains(cleaned) || matchedTokens.contains(cleaned)) continue;
            if (cleaned.matches("^[0-9]+$")) continue;
            boolean looksTechnical = cleaned.contains("+") || cleaned.contains("#")
                || cleaned.contains("/") || cleaned.contains(".")
                || cleaned.matches(".*(js|sql|db|api|ops|kit|net|cloud|ml|ai|css|xml|jvm|aws|gcp|azure).*")
                || (cleaned.length() >= 4 && cleaned.matches("^[a-z][a-z0-9-]+$"));
            if (looksTechnical && unrecognized.size() < 25) {
                unrecognized.add(cleaned);
            }
        }

        return new ExtractionResult(
            new ArrayList<>(matchedBySkillId.values()),
            new ArrayList<>(unrecognized),
            "RULE_BASED_KEYWORD_DICTIONARY"
        );
    }
}
