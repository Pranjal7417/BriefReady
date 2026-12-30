package com.briefready.analysis;

import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.BriefAnalysisResponse;
import com.briefready.api.brief.dto.BudgetTier;
import com.briefready.api.brief.dto.CustomizedPromptRequest;
import com.briefready.api.brief.dto.CustomizedPromptResponse;
import com.briefready.api.brief.dto.Deliverable;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.DevelopmentBlueprintRequest;
import com.briefready.api.brief.dto.DevelopmentBlueprintResponse;
import com.briefready.api.brief.dto.DevelopmentTimeline;
import com.briefready.api.brief.dto.DraftBrief;
import com.briefready.api.brief.dto.ExperienceLevel;
import com.briefready.api.brief.dto.ProjectComplexity;
import com.briefready.api.brief.dto.PromptDeliveryMode;
import com.briefready.api.brief.dto.PromptTargetMode;
import com.briefready.api.brief.dto.ReadinessAssessment;
import com.briefready.api.brief.dto.ReadinessStatus;
import com.briefready.api.brief.dto.Requirement;
import com.briefready.api.brief.dto.RequirementClassification;
import com.briefready.api.brief.dto.SelectedCategoryTech;
import com.briefready.api.brief.dto.TechGuidanceCategory;
import com.briefready.api.brief.dto.TechSelectionSource;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ToolCustomizedPromptServiceTest {

    private final DevelopmentBlueprintService blueprintService = new DevelopmentBlueprintService();
    private final CodingPromptService codingPromptService = new CodingPromptService();
    private final PhasedPromptService phasedPromptService = new PhasedPromptService();
    private final CustomizedPromptService customizedPromptService =
            new CustomizedPromptService(codingPromptService, phasedPromptService);

    @ParameterizedTest
    @CsvSource({
            "ANTIGRAVITY, Google Antigravity, MCP",
            "CURSOR, Cursor, .cursor/mcp.json",
            "CLAUDE_CODE, Claude Code, MCP",
            "CODEX, OpenAI Codex, internet",
            "GITHUB_COPILOT, GitHub Copilot, autonomous terminal",
            "GENERIC, Generic AI Coding Tool, automated terminal"
    })
    void customizesMasterAndPhaseWisePromptsForEverySupportedToolWithoutAssumingUnavailableCapabilities(
            AiCodingTool tool,
            String expectedDisplayName,
            String expectedGuardKeyword
    ) {
        BriefAnalysisResponse brief = buildSampleBrief();
        DeveloperPreferences prefs = buildPrefs(tool);
        DevelopmentBlueprintResponse blueprint = blueprintService.generate(
                new DevelopmentBlueprintRequest(brief, prefs, buildApprovedStack(), null)
        );

        CustomizedPromptResponse master = customizedPromptService.generate(
                new CustomizedPromptRequest(
                        brief,
                        prefs,
                        blueprint,
                        PromptDeliveryMode.MASTER,
                        PromptTargetMode.MASTER,
                        null,
                        null
                )
        );

        assertThat(master.deliveryMode()).isEqualTo(PromptDeliveryMode.MASTER);
        assertThat(master.phaseWisePrompts()).isNull();
        assertThat(master.masterPrompt()).isNotNull();
        assertThat(master.toolProfile().tool()).isEqualTo(tool);
        assertThat(master.toolProfile().displayName()).isEqualTo(expectedDisplayName);
        assertThat(master.toolProfile().doNotAssumeCapabilities())
                .anyMatch(guard -> guard.toLowerCase().contains(expectedGuardKeyword.toLowerCase()));
        assertThat(master.masterPrompt().promptMarkdown())
                .contains("## Tool-Specific Instructions & Capability Boundaries (" + expectedDisplayName + ")")
                .contains("Capability Boundary:");

        CustomizedPromptResponse phased = customizedPromptService.generate(
                new CustomizedPromptRequest(
                        brief,
                        prefs,
                        blueprint,
                        PromptDeliveryMode.PHASE_WISE,
                        null,
                        1500,
                        null
                )
        );

        assertThat(phased.deliveryMode()).isEqualTo(PromptDeliveryMode.PHASE_WISE);
        assertThat(phased.masterPrompt()).isNull();
        assertThat(phased.phaseWisePrompts()).isNotNull();
        assertThat(phased.toolProfile().executionGuidance()).isNotEmpty();
        assertThat(phased.phaseWisePrompts().sharedContextDigest()).contains(expectedDisplayName);
        assertThat(phased.phaseWisePrompts().prompts()).hasSize(5);
        assertThat(phased.phaseWisePrompts().prompts())
                .allSatisfy(p -> assertThat(p.promptText().length()).isLessThanOrEqualTo(1500));
    }

    private BriefAnalysisResponse buildSampleBrief() {
        return new BriefAnalysisResponse(
                "Build a client onboarding portal in 15 days. Do not include mobile apps.",
                List.of(new Requirement("REQ-1", "Project Type", "Client onboarding portal", RequirementClassification.CONFIRMED, "client onboarding portal", "Confirmed.")),
                List.of(),
                List.of(),
                List.of(),
                List.of(new Deliverable("DEL-1", "Client onboarding portal", "client onboarding portal", true, false)),
                List.of(),
                new DraftBrief("Onboarding Portal", "Overview", List.of("Client onboarding portal"), List.of("Native mobile apps"), "15 days", List.of("HTTPS only"), List.of("All tests pass")),
                List.of(),
                new ReadinessAssessment(ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY, ReadinessStatus.READY)
        );
    }

    private DeveloperPreferences buildPrefs(AiCodingTool tool) {
        return new DeveloperPreferences(
                ExperienceLevel.INTERMEDIATE,
                List.of("Java", "TypeScript"),
                BudgetTier.MODERATE,
                new BigDecimal("200"),
                ProjectComplexity.SIMPLE,
                new DevelopmentTimeline(15, "15-day sprint", true),
                tool,
                null,
                null
        );
    }

    private List<SelectedCategoryTech> buildApprovedStack() {
        return List.of(
                new SelectedCategoryTech(TechGuidanceCategory.FRONTEND, TechSelectionSource.RECOMMENDED, "React + TypeScript + Vite", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.BACKEND, TechSelectionSource.RECOMMENDED, "Java 21 + Spring Boot", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DATABASE, TechSelectionSource.RECOMMENDED, "Stateless In-Memory Processing", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.SECURITY, TechSelectionSource.RECOMMENDED, "HTTPS + CORS + Input Validation", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.TESTING, TechSelectionSource.RECOMMENDED, "Vitest + JUnit 5", true, null),
                new SelectedCategoryTech(TechGuidanceCategory.DEPLOYMENT, TechSelectionSource.RECOMMENDED, "Render + Vercel", true, null)
        );
    }
}
