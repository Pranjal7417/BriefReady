package com.briefready.analysis;

import com.briefready.ai.MockTechGuidanceAiProvider;
import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.CompatibilitySeverity;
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
import com.briefready.api.brief.dto.SelectedCategoryTech;
import com.briefready.api.brief.dto.TechCompatibilityIssue;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.TechGuidanceRequest;
import com.briefready.api.brief.dto.TechGuidanceResponse;
import com.briefready.api.brief.dto.TechSelectionSource;
import com.briefready.api.brief.dto.TechStackSelectionRequest;
import com.briefready.api.brief.dto.TechStackValidationResponse;
import com.briefready.api.brief.dto.UserApprovedTechDecision;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TechStackCompatibilityServiceTest {

    private final TechGuidanceService guidanceService = new TechGuidanceService(new MockTechGuidanceAiProvider());
    private final TechStackCompatibilityService compatibilityService = new TechStackCompatibilityService();

    @Test
    void acceptsMixedRecommendedAlternativeAndCustomSelectionsAndKeepsAiRecommendationsSeparateFromUserDecisions() {
        BriefAnalysisResponse brief = buildSampleBrief(List.of("Native mobile apps"));
        DeveloperPreferences prefs = buildPrefs(ExperienceLevel.INTERMEDIATE, 30, BudgetTier.MODERATE);
        TechGuidanceResponse aiGuidance = guidanceService.recommend(new TechGuidanceRequest(brief, prefs));

        List<SelectedCategoryTech> selections = List.of(
                new SelectedCategoryTech(TechGuidanceCategory.FRONTEND, TechSelectionSource.ALTERNATIVE, "Next.js (App Router)", true, "Chose SSR alternative"),
                new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.RECOMMENDED, "Java 21 + Spring Boot (Modular Monolith REST API)", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.RECOMMENDED, "Managed PostgreSQL (Single Primary Instance)", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.SECURITY, TechSelectionSource.CUSTOM, "Okta OIDC + Spring Security", true, "Enterprise tenant requirement"),
                new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.RECOMMENDED, "Vitest + JUnit 5 + MockMvc", false, "Team still reviewing E2E add-on"),
                new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.ALTERNATIVE, "Docker Compose on single VPS (DigitalOcean / Hetzner)", true, null)
        );

        TechStackValidationResponse response = compatibilityService.validate(
                new TechStackSelectionRequest(brief, prefs, aiGuidance, selections, "Stripe")
        );

        assertThat(response.compatible()).isTrue();
        assertThat(response.allRequiredCategoriesSelected()).isTrue();
        assertThat(response.missingCategories()).isEmpty();
        assertThat(response.compatibilityIssues()).isEmpty();

        // Strictly separates AI recommendations from user-approved technical decisions & unapproved proposals
        assertThat(response.boundaryNotice()).containsIgnoringCase("strictly separated");
        assertThat(response.aiRecommendations())
                .hasSize(6)
                .anySatisfy(ai -> {
                    assertThat(ai.category()).isEqualTo(TechGuidanceCategory.FRONTEND);
                    assertThat(ai.recommendedChoice()).contains("React");
                });

        assertThat(response.userApprovedTechnicalDecisions())
                .extracting(UserApprovedTechDecision::category, UserApprovedTechDecision::selectionSource, UserApprovedTechDecision::userApproved)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(TechGuidanceCategory.FRONTEND, TechSelectionSource.ALTERNATIVE, true),
                        org.assertj.core.groups.Tuple.tuple(TechGuidanceCategory.BACKEND, TechSelectionSource.RECOMMENDED, true),
                        org.assertj.core.groups.Tuple.tuple(TechGuidanceCategory.DATABASE, TechSelectionSource.RECOMMENDED, true),
                        org.assertj.core.groups.Tuple.tuple(TechGuidanceCategory.SECURITY, TechSelectionSource.CUSTOM, true),
                        org.assertj.core.groups.Tuple.tuple(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.ALTERNATIVE, true)
                );

        // TESTING had userApproved=false -> stays in unapprovedTechProposals, NEVER promoted to userApprovedTechnicalDecisions
        assertThat(response.unapprovedTechProposals())
                .singleElement()
                .satisfies(p -> {
                    assertThat(p.category()).isEqualTo(TechGuidanceCategory.TESTING);
                    assertThat(p.userApproved()).isFalse();
                });
    }

    @Test
    void detectsAndExplainsCrossLayerIncompatibilitiesOutOfScopeConflictsAndConstraintWarnings() {
        BriefAnalysisResponse brief = buildSampleBrief(List.of("Native mobile apps", "No payments"));
        DeveloperPreferences beginnerTightPrefs = buildPrefs(ExperienceLevel.BEGINNER, 14, BudgetTier.LOW);
        TechGuidanceResponse aiGuidance = guidanceService.recommend(new TechGuidanceRequest(brief, beginnerTightPrefs));

        List<SelectedCategoryTech> incompatibleSelections = List.of(
                // 1. Out-of-scope mobile framework
                new SelectedCategoryTech(TechGuidanceCategory.FRONTEND, TechSelectionSource.CUSTOM, "React Native mobile app", true, null),
                // 2. Java Spring Boot backend incompatible with Pytest & Cloudflare Workers
                new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.RECOMMENDED, "Java 21 + Spring Boot (Modular Monolith REST API)", true, null),
                // 3. SQLite incompatible with Kubernetes multi-instance / distributed deployment
                new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.CUSTOM, "SQLite", true, null),
                // 4. Pytest incompatible with Java Spring Boot
                new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.CUSTOM, "Pytest", true, null),
                // 5. Kubernetes + Cloudflare Workers conflict + constraint over-engineering warning
                new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.CUSTOM, "Kubernetes multi-instance cluster with Cloudflare Workers", true, null)
        );

        TechStackValidationResponse response = compatibilityService.validate(
                new TechStackSelectionRequest(brief, beginnerTightPrefs, aiGuidance, incompatibleSelections, "Razorpay")
        );

        assertThat(response.compatible()).isFalse();
        assertThat(response.allRequiredCategoriesSelected()).isFalse();
        assertThat(response.missingCategories()).containsExactly(TechGuidanceCategory.SECURITY);

        assertThat(response.compatibilityIssues())
                .extracting(TechCompatibilityIssue::code)
                .contains(
                        "OUT_OF_SCOPE_TECH_CONFLICT",
                        "WORKERS_RUNTIME_INCOMPATIBLE",
                        "SQLITE_DISTRIBUTED_HOST_CONFLICT",
                        "BACKEND_TESTING_LANGUAGE_MISMATCH",
                        "OUT_OF_SCOPE_PAYMENT_CONFLICT",
                        "OVER_ENGINEERED_FOR_CONSTRAINTS"
                );

        // Every compatibility issue has non-blank plain explanation and actionable resolution
        assertThat(response.compatibilityIssues())
                .allSatisfy(issue -> {
                    assertThat(issue.explanation()).isNotBlank();
                    assertThat(issue.suggestedResolution()).isNotBlank();
                    assertThat(issue.affectedCategories()).isNotEmpty();
                });

        // Verify warning vs error separation
        assertThat(response.compatibilityIssues())
                .anySatisfy(issue -> {
                    assertThat(issue.code()).isEqualTo("OVER_ENGINEERED_FOR_CONSTRAINTS");
                    assertThat(issue.severity()).isEqualTo(CompatibilitySeverity.WARNING);
                });
    }

    @Test
    void acceptsNotRequiredForUnnecessaryLayersWithoutSilentlyApprovingRecommendedTech() {
        BriefAnalysisResponse brief = buildSampleBrief(List.of("Native mobile apps"));
        DeveloperPreferences prefs = buildPrefs(ExperienceLevel.BEGINNER, 30, BudgetTier.LOW);
        TechGuidanceResponse aiGuidance = guidanceService.recommend(new TechGuidanceRequest(brief, prefs));

        String recFrontend = aiGuidance.recommendations().stream()
                .filter(r -> r.category() == TechGuidanceCategory.FRONTEND).findFirst().orElseThrow().recommendedChoice();
        String recSecurity = aiGuidance.recommendations().stream()
                .filter(r -> r.category() == TechGuidanceCategory.SECURITY).findFirst().orElseThrow().recommendedChoice();
        String recTesting = aiGuidance.recommendations().stream()
                .filter(r -> r.category() == TechGuidanceCategory.TESTING).findFirst().orElseThrow().recommendedChoice();

        List<SelectedCategoryTech> selections = List.of(
                new SelectedCategoryTech(TechGuidanceCategory.FRONTEND, TechSelectionSource.RECOMMENDED, recFrontend, false, null),
                new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.NOT_REQUIRED, "Not required for this project", true, "Static site MVP"),
                new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.NOT_REQUIRED, "Not required for this project", false, "No database needed"),
                new SelectedCategoryTech(TechGuidanceCategory.SECURITY, TechSelectionSource.RECOMMENDED, recSecurity, false, null),
                new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.RECOMMENDED, recTesting, false, null),
                new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.CUSTOM, "GitHub Pages static only", true, null)
        );

        TechStackValidationResponse response = compatibilityService.validate(
                new TechStackSelectionRequest(brief, prefs, aiGuidance, selections, null)
        );

        assertThat(response.compatible()).isTrue();
        assertThat(response.missingCategories()).isEmpty();
        assertThat(response.compatibilityIssues()).isEmpty();
        assertThat(response.userApprovedTechnicalDecisions())
                .extracting(UserApprovedTechDecision::category, UserApprovedTechDecision::selectionSource)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(TechGuidanceCategory.BACKEND, TechSelectionSource.NOT_REQUIRED),
                        org.assertj.core.groups.Tuple.tuple(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.CUSTOM)
                );
        assertThat(response.unapprovedTechProposals())
                .extracting(UserApprovedTechDecision::category)
                .containsExactlyInAnyOrder(
                        TechGuidanceCategory.FRONTEND,
                        TechGuidanceCategory.DATABASE,
                        TechGuidanceCategory.SECURITY,
                        TechGuidanceCategory.TESTING
                );
    }

    private BriefAnalysisResponse buildSampleBrief(List<String> outOfScope) {
        return new BriefAnalysisResponse(
                "Build a modern e-commerce web portal.",
                List.of(new Requirement("REQ-1", "Project Type", "Web portal", RequirementClassification.CONFIRMED, "web portal", "Confirmed.")),
                List.of(),
                List.of(),
                List.of(),
                List.of(new Deliverable("DEL-1", "Web portal", "web portal", true, false)),
                List.of(),
                new DraftBrief("Web Portal", "Overview", List.of("Web portal"), outOfScope, "30 days", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.MISSING, ReadinessStatus.READY, ReadinessStatus.MISSING)
        );
    }

    private DeveloperPreferences buildPrefs(ExperienceLevel experienceLevel, int days, BudgetTier budgetTier) {
        return new DeveloperPreferences(
                experienceLevel,
                List.of("Java", "TypeScript"),
                budgetTier,
                new BigDecimal("100"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(days, days + "-day sprint", true),
                AiCodingTool.CURSOR,
                null,
                null
        );
    }
}
