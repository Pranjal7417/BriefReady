package com.briefready.analysis;

import com.briefready.ai.AiProvider;
import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.AnalyzeRequest;
import com.briefready.api.brief.dto.AnswerStatus;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.CodingPromptRequest;
import com.briefready.api.brief.dto.CodingPromptResponse;
import com.briefready.api.brief.dto.DecisionRespondentRole;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentBlueprintRequest;
import com.briefready.api.brief.dto.DevelopmentBlueprintResponse;
import com.briefready.api.brief.dto.DevelopmentTimeline;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.EvidenceItem;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.PhasedPromptRequest;
import com.briefready.api.brief.dto.PhasedPromptResponse;
import com.briefready.api.brief.dto.ProjectComplexity;
import com.briefready.api.brief.dto.PromptTargetMode;
import com.briefready.api.brief.dto.QuestionInputType;
import com.briefready.api.brief.dto.QuestionOption;
import com.briefready.api.brief.dto.QuestionPriority;
import com.briefready.api.brief.dto.Questionnaire;
import com.briefready.api.brief.dto.QuestionnaireAnswer;
import com.briefready.api.brief.dto.QuestionnaireQuestion;
import com.briefready.api.brief.dto.QuestionnaireSubmission;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.RefineBriefRequest;
import com.briefready.api.brief.dto.RefineBriefResponse;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import com.briefready.api.brief.dto.SelectedCategoryTech;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.TechSelectionSource;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Focused regression suite verifying brief quality improvements:
 * <ul>
 *   <li>Semantic duplicate requirement removal across wording variants.</li>
 *   <li>Splitting compound features into actionable deliverables with source traceability.</li>
 *   <li>Separating client responsibilities from software scope, deliverables, and coding modules.</li>
 *   <li>Surfacing unresolved design, performance, and project decisions.</li>
 *   <li>Preserving confirmed timelines and exclusions across brief, checklist, blueprint, and prompts.</li>
 *   <li>Never converting suggested/AI-recommended features into confirmed scope.</li>
 * </ul>
 */
class BriefQualityImprovementRegressionTest {

    private final DevelopmentBlueprintService blueprintService = new DevelopmentBlueprintService();
    private final CodingPromptService codingPromptService = new CodingPromptService();
    private final PhasedPromptService phasedPromptService = new PhasedPromptService();
    private final BriefRefinementService refinementService = new BriefRefinementService(new QuestionnaireAnswerValidator());

    @Test
    void improvesBriefQualityAcrossSemanticDuplicatesCompoundFeaturesResponsibilitiesExclusionsAndUnresolvedDecisions() {
        String source = "Build a fast, modern e-commerce website in 15 days with user login, product catalog, and Stripe checkout. "
                + "User authentication is required. Client will provide brand assets and product copy. "
                + "Do not include native mobile apps.";

        AiProvider rawProvider = req -> new BriefAnalysisResponse(
                req.originalRequest(),
                List.of(
                        new Requirement("REQ-1", "Project Type", "Fast, modern e-commerce website", RequirementClassification.CONFIRMED, "fast, modern e-commerce website", "Explicit storefront."),
                        new Requirement("REQ-2", "Dates & Deadlines", "15-day duration", RequirementClassification.CONFIRMED, "15 days", "Confirmed 15-day timeline."),
                        new Requirement("REQ-3", "Features", "User login, product catalog, and Stripe checkout", RequirementClassification.CONFIRMED, "user login, product catalog, and Stripe checkout", "Compound storefront capabilities."),
                        // Semantic duplicate of "User login" using "User authentication"
                        new Requirement("REQ-4", "Features", "User authentication", RequirementClassification.CONFIRMED, "User authentication", "Duplicate authentication entry."),
                        // Client operational responsibility mistakenly tagged as Deliverable/Feature by provider
                        new Requirement("REQ-5", "Deliverables", "Client will provide brand assets and product copy", RequirementClassification.CONFIRMED, "Client will provide brand assets and product copy", "Client content handoff."),
                        new Requirement("REQ-6", "Constraints", "Do not include native mobile apps", RequirementClassification.CONFIRMED, "Do not include native mobile apps", "Explicit exclusion.")
                ),
                List.of(
                        new Requirement("REQ-U1", "Performance", "Fast page load expectations", RequirementClassification.UNCLEAR, "fast", "No latency or throughput numbers defined.")
                ),
                List.of(
                        new Requirement("REQ-M1", "Acceptance Criteria", "Launch UAT sign-off rules", RequirementClassification.MISSING, null, "Not mentioned.")
                ),
                List.of(
                        new EvidenceItem("EV-1", "User authentication", true, null, null, List.of("REQ-4")),
                        new EvidenceItem("EV-2", "user login", true, null, null, List.of("REQ-3"))
                ),
                List.of(
                        new Deliverable("DEL-1", "E-commerce website", "e-commerce website", true, false),
                        new Deliverable("DEL-2", "User login, product catalog, and Stripe checkout", "user login, product catalog, and Stripe checkout", true, false),
                        new Deliverable("DEL-3", "User authentication integration", "User authentication", true, false),
                        new Deliverable("DEL-4", "Client will provide brand assets and product copy", "Client will provide brand assets and product copy", true, false),
                        new Deliverable("DEL-SUGGESTED", "AI-recommended blog CMS", "blog CMS", false, false)
                ),
                List.of(),
                new DraftBrief("E-commerce MVP", "Draft", List.of(), List.of("Native mobile apps"), "30 days", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.MISSING)
        );

        BriefAnalysisResponse analysis = new BriefAnalysisService(rawProvider).analyze(new AnalyzeRequest(source));

        // 1. Semantic duplicates ("User authentication" vs compound "User login...") are removed,
        // and vague "fast, modern" splits into confirmed core + separate Design Details and Performance unclear items
        assertThat(analysis.confirmedRequirements())
                .anyMatch(r -> r.description().equals("E-commerce website"))
                .filteredOn(r -> r.description().toLowerCase().contains("authentication")
                        || r.description().toLowerCase().contains("user login"))
                .hasSize(1);
        assertThat(analysis.confirmedRequirements())
                .anySatisfy(r -> {
                    assertThat(r.id()).isEqualTo("REQ-5");
                    assertThat(r.category()).isEqualTo("Responsibilities");
                });

        // 2. Unresolved Design Details, Performance, and Project Decisions are preserved distinctly
        assertThat(analysis.unclearRequirements())
                .anySatisfy(u -> assertThat(u.category()).isEqualTo("Design Details"))
                .anySatisfy(u -> assertThat(u.category()).isEqualTo("Performance"));
        assertThat(analysis.missingDecisions())
                .anySatisfy(m -> assertThat(m.category()).isEqualTo("Acceptance Criteria"))
                .anySatisfy(m -> assertThat(m.category()).isEqualTo("Dates & Deadlines"));

        // 3. Compound deliverables split into actionable items; client responsibility & ungrounded suggestions stay out of confirmed checklist
        List<Deliverable> confirmedDeliverables = analysis.deliverables().stream()
                .filter(Deliverable::confirmed)
                .toList();
        assertThat(confirmedDeliverables)
                .extracting(Deliverable::description)
                .containsExactlyInAnyOrder("E-commerce website", "User login", "Product catalog", "Stripe checkout")
                .noneMatch(desc -> desc.toLowerCase().contains("provide brand assets"))
                .noneMatch(desc -> desc.toLowerCase().contains("blog cms"))
                .noneMatch(desc -> desc.toLowerCase().contains("mobile app"));

        // 4. DraftBrief keeps confirmed timeline (15 days), exclusions, separated client responsibilities, unresolved design/performance, and split scope
        DraftBrief brief = analysis.draftBrief();
        assertThat(brief.timeline()).contains("15-day duration").doesNotContain("30 days");
        assertThat(brief.outOfScope())
                .anyMatch(item -> item.toLowerCase().contains("native mobile apps"));
        assertThat(brief.inScope())
                .contains("E-commerce website", "User login", "Product catalog", "Stripe checkout")
                .noneMatch(item -> item.toLowerCase().contains("provide brand assets"))
                .noneMatch(item -> item.toLowerCase().contains("mobile app"))
                .noneMatch(item -> item.toLowerCase().contains("blog cms"));
        assertThat(brief.overview())
                .doesNotContain("Client responsibilities")
                .doesNotContain("provide brand assets");
        assertThat(brief.responsibilities())
                .anyMatch(item -> item.toLowerCase().contains("provide brand assets"));
        assertThat(brief.designAndPerformance())
                .anyMatch(item -> item.contains("Design") && item.toLowerCase().contains("modern"))
                .anyMatch(item -> item.contains("Performance"));
        assertThat(brief.constraints())
                .noneMatch(c -> c.toLowerCase().contains("modern"))
                .noneMatch(c -> c.toLowerCase().contains("provide brand assets"));
        assertThat(brief.openDecisions())
                .anySatisfy(decision -> {
                    assertThat(decision.description().toLowerCase()).contains("shipping");
                    assertThat(decision.linkedQuestionId()).isNotBlank();
                    assertThat(decision.linkedQuestionPrompt()).containsIgnoringCase("shipping");
                });

        // 5. Blueprint + Coding Prompts (Master & Phase-Wise) stay synchronized with checklist, exclusions, timeline, and client responsibilities
        DeveloperPreferences prefsWith30dDefault = new DeveloperPreferences(
                ExperienceLevel.INTERMEDIATE,
                List.of("TypeScript", "Java"),
                BudgetTier.MODERATE,
                new BigDecimal("500"),
                ProjectComplexity.MODERATE,
                new DevelopmentTimeline(30, "30-day target", false),
                AiCodingTool.ANTIGRAVITY,
                null,
                null
        );
        List<SelectedCategoryTech> approvedStack = List.of(
                new SelectedCategoryTech(TechGuidanceCategory.FRONTEND, TechSelectionSource.RECOMMENDED, "React + TypeScript", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.RECOMMENDED, "Java 21 + Spring Boot", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.RECOMMENDED, "PostgreSQL", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.SECURITY, TechSelectionSource.RECOMMENDED, "HTTPS + Validation", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.RECOMMENDED, "Vitest + JUnit 5", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.RECOMMENDED, "Render + Vercel", true, null)
        );

        DevelopmentBlueprintResponse blueprint = blueprintService.generate(
                new DevelopmentBlueprintRequest(analysis, prefsWith30dDefault, approvedStack, "Stripe")
        );
        assertThat(blueprint.modules())
                .extracting(m -> m.name())
                .noneMatch(name -> name.toLowerCase().contains("provide brand assets"))
                .noneMatch(name -> name.toLowerCase().contains("blog cms"))
                .noneMatch(name -> name.toLowerCase().contains("mobile app"));
        assertThat(blueprint.unresolvedDecisions())
                .anyMatch(u -> u.category().equals("Design Details"))
                .anyMatch(u -> u.category().equals("Performance"));

        CodingPromptResponse masterPrompt = codingPromptService.generate(
                new CodingPromptRequest(analysis, prefsWith30dDefault, blueprint, PromptTargetMode.MASTER, null)
        );
        assertThat(masterPrompt.includedConfirmedFeatures())
                .contains("E-commerce website", "User login", "Product catalog", "Stripe checkout")
                .noneMatch(f -> f.toLowerCase().contains("provide brand assets"))
                .noneMatch(f -> f.toLowerCase().contains("blog cms"));
        assertThat(masterPrompt.promptMarkdown())
                .contains("15 days")
                .contains("Client Responsibilities & Ownership (Non-Software Scope")
                .contains("Client will provide brand assets and product copy")
                .contains("[DO NOT BUILD]")
                .contains("Native mobile apps");

        PhasedPromptResponse phasedPrompt = phasedPromptService.generate(
                new PhasedPromptRequest(analysis, prefsWith30dDefault, blueprint, 1800)
        );
        assertThat(phasedPrompt.sharedContextDigest())
                .contains("15d")
                .contains("Client Responsibilities (Non-Software)")
                .contains("Native mobile apps");
    }

    @Test
    void neverPromotesSuggestedDeveloperOrAiFeaturesIntoConfirmedScopeOrDeliverablesDuringRefinement() {
        String source = "Build a client booking website in 10 days.";
        BriefAnalysisResponse current = new BriefAnalysisResponse(
                source,
                List.of(
                        new Requirement("REQ-1", "Project Type", "Client booking website", RequirementClassification.CONFIRMED, "client booking website", "Explicitly requested."),
                        new Requirement("REQ-2", "Dates & Deadlines", "10-day duration", RequirementClassification.CONFIRMED, "10 days", "Explicit duration.")
                ),
                List.of(),
                List.of(
                        new Requirement("REQ-M1", "Features", "AI smart chatbot assistant", RequirementClassification.MISSING, null, "Suggested optional feature not confirmed by client.")
                ),
                List.of(),
                List.of(
                        new Deliverable("DEL-1", "Client booking website", "client booking website", true, false)
                ),
                List.of(),
                new DraftBrief("Booking MVP", "Overview", List.of("Client booking website"), List.of(), "10 days", List.of(), List.of()),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.MISSING, ReadinessStatus.MISSING, ReadinessStatus.MISSING)
        );

        Questionnaire questionnaire = new Questionnaire(
                "QNR-1",
                "Clarification",
                List.of(
                        new QuestionnaireQuestion(
                                "Q-1",
                                "Should AI smart chatbot assistant be included?",
                                "Optional feature discovery",
                                QuestionPriority.LOW,
                                "scope",
                                QuestionInputType.SINGLE_CHOICE,
                                List.of(new QuestionOption("OPT-INCLUDE", "Include AI smart chatbot assistant", "Suggested feature.")),
                                List.of("REQ-M1"),
                                true,
                                true,
                                true,
                                null,
                                null,
                                null
                        )
                )
        );

        // Developer / AI marks the suggested option WITHOUT clientApproved = true
        QuestionnaireSubmission unapprovedSubmission = new QuestionnaireSubmission(
                "QNR-1",
                List.of(
                        new QuestionnaireAnswer(
                                "Q-1",
                                QuestionInputType.SINGLE_CHOICE,
                                AnswerStatus.ANSWERED,
                                List.of("OPT-INCLUDE"),
                                null,
                                null,
                                null,
                                null,
                                "Suggested by developer",
                                DecisionRespondentRole.DEVELOPER,
                                false
                        )
                )
        );

        RefineBriefResponse refined = refinementService.refine(new RefineBriefRequest(current, questionnaire, unapprovedSubmission));
        BriefAnalysisResponse refinedBriefAnalysis = refined.refinedBriefAnalysis();

        assertThat(refinedBriefAnalysis.confirmedRequirements())
                .noneMatch(r -> r.description().toLowerCase().contains("chatbot"));
        assertThat(refinedBriefAnalysis.deliverables())
                .filteredOn(Deliverable::confirmed)
                .noneMatch(d -> d.description().toLowerCase().contains("chatbot"));
        assertThat(refinedBriefAnalysis.draftBrief().inScope())
                .noneMatch(item -> item.toLowerCase().contains("chatbot"));
        assertThat(refinedBriefAnalysis.unclearRequirements())
                .anyMatch(u -> u.description().toLowerCase().contains("chatbot")
                        && u.explanation().toLowerCase().contains("pending client approval"));
        assertThat(refinedBriefAnalysis.deliverables())
                .anyMatch(d -> !d.confirmed() && d.description().toLowerCase().contains("chatbot"));
    }
}
