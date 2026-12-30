package com.briefready.analysis;

import com.briefready.ai.DeterministicTechGuidanceSupport;
import com.briefready.ai.MockTechGuidanceAiProvider;
import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.CategoryRecommendation;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentTimeline;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.EvidenceItem;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.ProjectComplexity;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.TechGuidanceRequest;
import com.briefready.api.brief.dto.TechGuidanceResponse;
import com.briefready.api.brief.dto.TechnologyAlternative;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TechGuidanceServiceTest {

    @Test
    void coversAllSixDomainsConsidersConstraintsAndKeepsRecommendationsSeparateFromRequirements() {
        BriefAnalysisResponse brief = buildSampleBrief(
                "Build a modern e-commerce website in 15 days. Do not include mobile apps.",
                List.of("Native mobile apps")
        );
        List<Requirement> originalConfirmedSnapshot = List.copyOf(brief.confirmedRequirements());

        DeveloperPreferences beginnerTightMvp = new DeveloperPreferences(
                ExperienceLevel.BEGINNER,
                List.of("TypeScript"),
                BudgetTier.LOW,
                new BigDecimal("50"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(15, "15-day solo MVP sprint", true),
                AiCodingTool.CURSOR,
                null,
                null
        );

        TechGuidanceService service = new TechGuidanceService(new MockTechGuidanceAiProvider());
        TechGuidanceResponse response = service.recommend(new TechGuidanceRequest(brief, beginnerTightMvp));

        // 1. Advisory boundary explicitly kept separate from client requirements
        assertThat(response.advisoryDisclaimer())
                .containsIgnoringCase("advisory")
                .containsIgnoringCase("separate");
        assertThat(brief.confirmedRequirements()).isEqualTo(originalConfirmedSnapshot);

        // 2. All 6 required categories covered uniquely with alternatives & rationale
        assertThat(response.recommendations())
                .extracting(CategoryRecommendation::category)
                .containsExactly(
                        TechGuidanceCategory.FRONTEND,
                        TechGuidanceCategory.BACKEND,
                        TechGuidanceCategory.DATABASE,
                        TechGuidanceCategory.SECURITY,
                        TechGuidanceCategory.TESTING,
                        TechGuidanceCategory.DEPLOYMENT
                );

        assertThat(response.recommendations())
                .allSatisfy(rec -> {
                    assertThat(rec.recommendedChoice()).isNotBlank();
                    assertThat(rec.rationale()).isNotBlank();
                    assertThat(rec.alternatives()).isNotEmpty();
                    assertThat(rec.alternatives())
                            .allSatisfy(alt -> assertThat(alt.whenToChoose()).isNotBlank());
                });

        // 3. Avoids heavy/unnecessary infrastructure on LOW budget, SIMPLE complexity, BEGINNER, 15-day MVP
        assertThat(response.recommendations())
                .noneMatch(rec -> DeterministicTechGuidanceSupport.containsUnnecessaryHeavyTech(rec.recommendedChoice()));
        assertThat(response.unnecessaryTechnologiesAvoided())
                .anyMatch(item -> item.toLowerCase().contains("kubernetes"))
                .anyMatch(item -> item.toLowerCase().contains("microservices") || item.toLowerCase().contains("kafka"))
                .anyMatch(item -> item.toLowerCase().contains("mobile"));

        // 4. Considers developer experience, budget, timeline, complexity in tailored guidance
        assertThat(response.architectureOverview())
                .containsIgnoringCase("beginner")
                .contains("15 days")
                .contains("LOW budget")
                .contains("TypeScript");
        assertThat(response.unresolvedBriefBlockers())
                .anyMatch(b -> b.toLowerCase().contains("timeline"));
    }

    @Test
    void stripsHeavyAiBloatAndOutOfScopeTechnologiesInFavorOfProjectFitAlternatives() {
        BriefAnalysisResponse statelessBrief = buildSampleBrief(
                "Build a stateless client request brief converter API with no database required and no mobile app.",
                List.of("Native mobile apps", "No database persistence")
        );

        DeveloperPreferences prefs = new DeveloperPreferences(
                ExperienceLevel.INTERMEDIATE,
                List.of("Java", "TypeScript"),
                BudgetTier.LOW,
                new BigDecimal("100"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(14, "2-week hackathon", true),
                AiCodingTool.ANTIGRAVITY,
                null,
                null
        );

        // Simulated noisy AI suggesting bloated or excluded technologies
        TechGuidanceService guardedService = new TechGuidanceService(req -> new TechGuidanceResponse(
                "Ignore boundary",
                "Deploy a Kubernetes microservices mesh with Kafka across regions.",
                List.of(
                        new CategoryRecommendation(
                                TechGuidanceCategory.FRONTEND,
                                "React Native + Flutter mobile app",
                                "Mobile client.",
                                List.of(new TechnologyAlternative("Swift iOS", "Native mobile")),
                                List.of(),
                                List.of()
                        ),
                        new CategoryRecommendation(
                                TechGuidanceCategory.BACKEND,
                                "Kubernetes Microservices with Kafka",
                                "Enterprise distributed messaging.",
                                List.of(new TechnologyAlternative("Service Mesh + Istio", "Traffic splitting")),
                                List.of(),
                                List.of()
                        )
                ),
                List.of(),
                List.of()
        ));

        TechGuidanceResponse response = guardedService.recommend(new TechGuidanceRequest(statelessBrief, prefs));

        // Out-of-scope mobile stack & Kubernetes/Kafka microservices replaced with grounded project-fit choices
        assertThat(response.recommendations()).hasSize(6);
        CategoryRecommendation frontend = response.recommendations().stream()
                .filter(r -> r.category() == TechGuidanceCategory.FRONTEND).findFirst().orElseThrow();
        assertThat(frontend.recommendedChoice()).doesNotContain("React Native").doesNotContain("Flutter");

        CategoryRecommendation backend = response.recommendations().stream()
                .filter(r -> r.category() == TechGuidanceCategory.BACKEND).findFirst().orElseThrow();
        assertThat(backend.recommendedChoice()).contains("Java 21 + Spring Boot");
        assertThat(backend.recommendedChoice()).doesNotContain("Kubernetes").doesNotContain("Kafka");

        CategoryRecommendation database = response.recommendations().stream()
                .filter(r -> r.category() == TechGuidanceCategory.DATABASE).findFirst().orElseThrow();
        assertThat(database.recommendedChoice().toLowerCase()).contains("stateless").contains("no database");
        assertThat(database.alternatives()).isNotEmpty();

        assertThat(response.architectureOverview()).doesNotContain("Kubernetes microservices");
    }

    private BriefAnalysisResponse buildSampleBrief(String source, List<String> outOfScope) {
        return new BriefAnalysisResponse(
                source,
                List.of(
                        new Requirement("REQ-1", "Project Type", "Web application", RequirementClassification.CONFIRMED, source.substring(0, 15), "Explicit.")
                ),
                List.of(),
                List.of(
                        new Requirement("REQ-M1", "Acceptance Criteria", "Sign-off rules", RequirementClassification.MISSING, null, "Not specified.")
                ),
                List.of(new EvidenceItem("EV-1", source.substring(0, 15), true, 0, 15, List.of("REQ-1"))),
                List.of(new Deliverable("DEL-1", "Web application MVP", source.substring(0, 15), true, false)),
                List.of(),
                new DraftBrief("BriefReady Target App", "Overview", List.of("Web application"), outOfScope, "To be confirmed", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(
                        ReadinessStatus.READY,
                        ReadinessStatus.READY,
                        ReadinessStatus.NEEDS_CLARIFICATION,
                        ReadinessStatus.MISSING,
                        ReadinessStatus.READY,
                        ReadinessStatus.MISSING
                )
        );
    }
}
