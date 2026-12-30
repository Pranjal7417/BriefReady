package com.briefready.analysis;

import com.briefready.ai.MockTechGuidanceAiProvider;
import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.CategoryRecommendation;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentTimeline;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.ProjectComplexity;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import com.briefready.api.brief.dto.TechExplanationRequest;
import com.briefready.api.brief.dto.TechExplanationResponse;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.TechGuidanceRequest;
import com.briefready.api.brief.dto.TechGuidanceResponse;
import com.briefready.api.brief.dto.TechnologyAlternative;
import com.briefready.api.brief.dto.TechnologyExplanation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class TechnologyExplanationServiceTest {

    private static final List<String> DISALLOWED_JARGON = List.of(
            "virtual dom", "reconciliation", "mvcc", "control plane",
            "sidecar", "sharding", "polymorphism", "idempotency", "hydration", "fiber tree"
    );

    @Test
    void explainsEveryRecommendedTechnologyIndependentlyWithProjectContextAndZeroHeavyJargon() {
        BriefAnalysisResponse brief = new BriefAnalysisResponse(
                "Build a modern e-commerce website in 15 days.",
                List.of(new Requirement("REQ-1", "Project Type", "E-commerce website", RequirementClassification.CONFIRMED, "e-commerce website", "Explicit.")),
                List.of(),
                List.of(),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "E-commerce storefront", "e-commerce website", true, false),
                        new Deliverable("DEL-2", "Stripe card checkout", null, true, false)
                ),
                List.of(),
                new DraftBrief("E-commerce Website", "Online storefront", List.of("E-commerce storefront"), List.of("Native mobile apps"), "15-day duration", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.NEEDS_CLARIFICATION, ReadinessStatus.MISSING, ReadinessStatus.READY, ReadinessStatus.MISSING)
        );

        DeveloperPreferences prefs = new DeveloperPreferences(
                ExperienceLevel.BEGINNER,
                List.of("TypeScript", "Java"),
                BudgetTier.LOW,
                new BigDecimal("50"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(15, "15-day solo MVP", true),
                AiCodingTool.CURSOR,
                null,
                null
        );

        TechGuidanceService guidanceService = new TechGuidanceService(new MockTechGuidanceAiProvider());
        TechGuidanceResponse guidance = guidanceService.recommend(new TechGuidanceRequest(brief, prefs));

        List<TechnologyExplanation> explanations = guidance.technologyExplanations();

        // Compound choices like "React + TypeScript + Vite + Tailwind CSS" are unpacked into independent items
        assertThat(explanations)
                .extracting(TechnologyExplanation::name)
                .contains("React", "TypeScript", "Vite", "Tailwind CSS", "Java 21", "Spring Boot", "Vitest", "Docker");

        // All 6 categories represented among individual explanations
        assertThat(explanations)
                .extracting(TechnologyExplanation::category)
                .contains(
                        TechGuidanceCategory.FRONTEND,
                        TechGuidanceCategory.BACKEND,
                        TechGuidanceCategory.DATABASE,
                        TechGuidanceCategory.SECURITY,
                        TechGuidanceCategory.TESTING,
                        TechGuidanceCategory.DEPLOYMENT
                );

        // Every individual technology contains all required plain-language fields + project context
        assertThat(explanations)
                .allSatisfy(exp -> {
                    assertThat(exp.id()).startsWith("TECH-");
                    assertThat(exp.whatItIs()).isNotBlank();
                    assertThat(exp.whyRecommended()).isNotBlank();
                    assertThat(exp.projectSpecificUse())
                            .isNotBlank()
                            .contains("E-commerce");
                    assertThat(exp.advantages()).isNotEmpty();
                    assertThat(exp.limitations()).isNotEmpty();
                    assertThat(exp.beginnerExplanation()).isNotBlank();

                    String allText = (exp.whatItIs() + " " + exp.whyRecommended() + " "
                            + exp.projectSpecificUse() + " " + exp.beginnerExplanation()).toLowerCase(Locale.ROOT);
                    for (String jargon : DISALLOWED_JARGON) {
                        assertThat(allText).doesNotContain(jargon);
                    }
                });
    }

    @Test
    void explainsCustomOrStandaloneCategoryRecommendationsViaExplanationService() {
        BriefAnalysisResponse brief = new BriefAnalysisResponse(
                "Build a B2B invoice portal with PDF export.",
                List.of(new Requirement("REQ-1", "Project Type", "B2B invoice portal", RequirementClassification.CONFIRMED, "B2B invoice portal", "Explicit.")),
                List.of(),
                List.of(),
                List.of(),
                List.of(new Deliverable("DEL-1", "PDF invoice export", "PDF export", true, false)),
                List.of(),
                new DraftBrief("Invoice Portal", "Overview", List.of("PDF export"), List.of(), "To be confirmed", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.MISSING, ReadinessStatus.MISSING, ReadinessStatus.MISSING, ReadinessStatus.MISSING)
        );

        DeveloperPreferences prefs = new DeveloperPreferences(
                ExperienceLevel.INTERMEDIATE,
                List.of("Python"),
                BudgetTier.MODERATE,
                null,
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(21, "3 weeks", false),
                AiCodingTool.CLAUDE_CODE,
                null,
                null
        );

        TechnologyExplanationService explanationService = new TechnologyExplanationService();
        TechExplanationResponse response = explanationService.explain(
                new TechExplanationRequest(
                        brief,
                        prefs,
                        List.of(
                                new CategoryRecommendation(
                                        TechGuidanceCategory.FRONTEND,
                                        "Vue 3 + TypeScript",
                                        "Simple reactive screens for invoice tables.",
                                        List.of(new TechnologyAlternative("React", "If team already knows React.")),
                                        List.of("Micro-frontends"),
                                        List.of("DEL-1: PDF invoice export")
                                ),
                                new CategoryRecommendation(
                                        TechGuidanceCategory.BACKEND,
                                        "FastAPI + Python",
                                        "Clean Python endpoints matching team preference.",
                                        List.of(new TechnologyAlternative("Django", "If built-in admin panel is desired.")),
                                        List.of("Kubernetes"),
                                        List.of("REQ-1: B2B invoice portal")
                                )
                        )
                )
        );

        assertThat(response.advisoryDisclaimer()).containsIgnoringCase("advisory");
        assertThat(response.explanations())
                .extracting(TechnologyExplanation::name, TechnologyExplanation::category)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("Vue 3", TechGuidanceCategory.FRONTEND),
                        org.assertj.core.groups.Tuple.tuple("TypeScript", TechGuidanceCategory.FRONTEND),
                        org.assertj.core.groups.Tuple.tuple("Python", TechGuidanceCategory.BACKEND),
                        org.assertj.core.groups.Tuple.tuple("FastAPI", TechGuidanceCategory.BACKEND)
                );
        assertThat(response.explanations().get(0).projectSpecificUse()).contains("Invoice Portal");
        assertThat(response.explanations().get(0).advantages()).isNotEmpty();
        assertThat(response.explanations().get(0).limitations()).isNotEmpty();
    }
}
