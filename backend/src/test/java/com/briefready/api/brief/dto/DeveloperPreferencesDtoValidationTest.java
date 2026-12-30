package com.briefready.api.brief.dto;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class DeveloperPreferencesDtoValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;
    private static ObjectMapper objectMapper;

    @BeforeAll
    static void setUp() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
        objectMapper = JsonMapper.builder().findAndAddModules().build();
    }

    @AfterAll
    static void tearDown() {
        validatorFactory.close();
    }

    @Test
    void acceptsBeginnerIntermediateAndExperiencedPreferencesWithAllSupportedFields() {
        DeveloperPreferences beginner = new DeveloperPreferences(
                ExperienceLevel.BEGINNER,
                List.of("TypeScript", "JavaScript"),
                BudgetTier.LOW,
                new BigDecimal("0"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(15, "15-day solo MVP build", true),
                AiCodingTool.CURSOR,
                null,
                "Prefer guided file-by-file instructions."
        );
        assertThat(validator.validate(beginner)).isEmpty();

        DeveloperPreferences intermediate = new DeveloperPreferences(
                ExperienceLevel.INTERMEDIATE,
                List.of("Java", "TypeScript"),
                BudgetTier.MODERATE,
                new BigDecimal("250.00"),
                ProjectComplexity.MODERATE,
                new DevelopmentTimeline(30, "4 weeks with weekly staging demos", false),
                AiCodingTool.CLAUDE_CODE,
                null,
                null
        );
        assertThat(validator.validate(intermediate)).isEmpty();

        DeveloperPreferences experiencedOtherTool = new DeveloperPreferences(
                ExperienceLevel.EXPERIENCED,
                List.of("Go", "TypeScript", "SQL"),
                BudgetTier.FLEXIBLE,
                new BigDecimal("5000"),
                ProjectComplexity.COMPLEX,
                new DevelopmentTimeline(90, "Q1 multi-service rollout", true),
                AiCodingTool.OTHER,
                "Zed Agent",
                "Keep clean module boundaries and contract tests."
        );
        assertThat(validator.validate(experiencedOtherTool)).isEmpty();
    }

    @Test
    void rejectsMissingRequiredFieldsInvalidLanguagesAndOtherToolWithoutCustomName() {
        DeveloperPreferences invalid = new DeveloperPreferences(
                null,
                List.of(" "),
                null,
                new BigDecimal("-100"),
                null,
                new DevelopmentTimeline(0, "", false),
                AiCodingTool.OTHER,
                "   ",
                null
        );

        Set<ConstraintViolation<DeveloperPreferences>> violations = validator.validate(invalid);
        assertThat(violations)
                .extracting(v -> v.getPropertyPath().toString())
                .contains(
                        "experienceLevel",
                        "preferredLanguages[0].<list element>",
                        "budgetTier",
                        "maxBudgetUsd",
                        "projectComplexity",
                        "developmentTimeline.durationDays",
                        "developmentTimeline.summary",
                        "customAiToolValid"
                );
    }

    @Test
    void rejectsEmptyAndDuplicateLanguagesAndExcessiveTimelineDuration() {
        DeveloperPreferences emptyLanguages = new DeveloperPreferences(
                ExperienceLevel.BEGINNER,
                List.of(),
                BudgetTier.LOW,
                null,
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(14, "2 weeks", false),
                AiCodingTool.GITHUB_COPILOT,
                null,
                null
        );
        assertThat(validator.validate(emptyLanguages))
                .extracting(v -> v.getPropertyPath().toString())
                .contains("preferredLanguages");

        DeveloperPreferences duplicateLanguages = new DeveloperPreferences(
                ExperienceLevel.INTERMEDIATE,
                List.of("Java", "java"),
                BudgetTier.MODERATE,
                null,
                ProjectComplexity.MODERATE,
                new DevelopmentTimeline(2000, "Multi-year", false),
                AiCodingTool.ANTIGRAVITY,
                null,
                null
        );
        assertThat(validator.validate(duplicateLanguages))
                .extracting(v -> v.getPropertyPath().toString())
                .contains("preferredLanguagesDistinct", "developmentTimeline.durationDays");
    }

    @Test
    void developerPreferencesExampleJsonDeserializesAndPassesValidation() throws Exception {
        Path exampleFile = Path.of("..", "docs", "examples", "developer-preferences.example.json").normalize();
        DeveloperPreferences example = objectMapper.readValue(exampleFile.toFile(), DeveloperPreferences.class);

        assertThat(validator.validate(example)).isEmpty();
        assertThat(example.experienceLevel()).isEqualTo(ExperienceLevel.INTERMEDIATE);
        assertThat(example.preferredLanguages()).containsExactly("Java", "TypeScript");
        assertThat(example.budgetTier()).isEqualTo(BudgetTier.MODERATE);
        assertThat(example.projectComplexity()).isEqualTo(ProjectComplexity.MODERATE);
        assertThat(example.developmentTimeline().durationDays()).isEqualTo(15);
        assertThat(example.preferredAiTool()).isEqualTo(AiCodingTool.CURSOR);
    }
}
