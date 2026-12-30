package com.briefready.analysis;

import com.briefready.api.brief.dto.AiCodingTool;
import com.briefready.api.brief.dto.DeveloperPreferences;
import com.briefready.api.brief.dto.PromptDeliveryMode;
import com.briefready.api.brief.dto.ToolCustomizationProfile;

import java.util.List;

/**
 * Provides conservative, tool-specific instructions and capability boundaries for
 * Google Antigravity, Cursor, Claude Code, Codex, GitHub Copilot, and Generic AI coding tools
 * across both Master and Phase-Wise prompt modes without assuming unavailable tool capabilities.
 */
final class ToolPromptCustomizationSupport {

    private ToolPromptCustomizationSupport() {
    }

    static ToolCustomizationProfile buildProfile(DeveloperPreferences prefs, PromptDeliveryMode mode) {
        AiCodingTool tool = prefs.preferredAiTool();
        String displayName = resolveDisplayName(prefs);

        return switch (tool) {
            case ANTIGRAVITY -> new ToolCustomizationProfile(
                    AiCodingTool.ANTIGRAVITY,
                    displayName,
                    mode,
                    mode == PromptDeliveryMode.MASTER
                            ? List.of(
                                    "Organize changes into explicit checkpoints (backend -> tests -> frontend -> verification) before coding.",
                                    "Read existing files cleanly and keep edits local to verified module scope.",
                                    "Run local test and build commands after edits and report exact pass/fail counts."
                            )
                            : List.of(
                                    "Execute only the active phase checkpoint and stop cleanly before moving to the next phase.",
                                    "Verify the phase's explicit local commands pass before reporting completion."
                            ),
                    List.of(
                            "Do NOT assume external MCP plugins, browser subagent previews, or live external API keys are configured.",
                            "Do NOT assume permission to push to remote Git repositories or deploy to cloud environments."
                    )
            );
            case CURSOR -> new ToolCustomizationProfile(
                    AiCodingTool.CURSOR,
                    displayName,
                    mode,
                    mode == PromptDeliveryMode.MASTER
                            ? List.of(
                                    "Inspect matching workspace files and existing conventions before applying targeted multi-file edits.",
                                    "Keep each DTO/component aligned across backend records and frontend TypeScript interfaces.",
                                    "Suggest exact local terminal commands for tests and type checks."
                            )
                            : List.of(
                                    "Apply small, file-scoped edits limited strictly to this phase's listed deliverables.",
                                    "Pause after completing verification checks so the developer can review the diff before pasting the next phase."
                            ),
                    List.of(
                            "Do NOT assume custom .cursor/mcp.json servers, external web docs tools, or cloud background agents exist.",
                            "Do NOT assume live production credentials, database connections, or paid SaaS sandboxes are available."
                    )
            );
            case CLAUDE_CODE -> new ToolCustomizationProfile(
                    AiCodingTool.CLAUDE_CODE,
                    displayName,
                    mode,
                    mode == PromptDeliveryMode.MASTER
                            ? List.of(
                                    "Read target files first to match repo patterns, then implement minimal, single-purpose edits.",
                                    "Run project test suites locally and fix any failing assertions before finishing."
                            )
                            : List.of(
                                    "Treat this phase as an isolated repository task: keep diffs strictly bounded to the phase objective.",
                                    "Verify tests pass locally and stop cleanly without pulling forward later phase features."
                            ),
                    List.of(
                            "Do NOT assume custom MCP servers, network/web fetch access, or external deployment credentials are enabled.",
                            "Do NOT assume git push, force operations, or external ticket trackers are accessible."
                    )
            );
            case CODEX -> new ToolCustomizationProfile(
                    AiCodingTool.CODEX,
                    displayName,
                    mode,
                    mode == PromptDeliveryMode.MASTER
                            ? List.of(
                                    "Produce deterministic, repository-consistent patches with complete imports, validation annotations, and tests.",
                                    "Work strictly offline against local workspace files and local build dependencies."
                            )
                            : List.of(
                                    "Emit one compact patch per phase respecting prior phase interfaces and file paths.",
                                    "Include reproducible local test assertions and halt at the end of the phase diff."
                            ),
                    List.of(
                            "Do NOT assume live internet access, external package downloads, or running browser inspection tools.",
                            "Do NOT assume live API keys, running databases, or external cloud sandboxes exist during execution."
                    )
            );
            case GITHUB_COPILOT -> new ToolCustomizationProfile(
                    AiCodingTool.GITHUB_COPILOT,
                    displayName,
                    mode,
                    mode == PromptDeliveryMode.MASTER
                            ? List.of(
                                    "Structure edits clearly file by file with explicit file paths, interfaces, and test stubs the developer can apply in IDE Chat/Edits.",
                                    "Provide clear manual terminal verification commands for the developer to execute in the workspace."
                            )
                            : List.of(
                                    "Output small, copy-friendly file diffs limited strictly to this phase's files.",
                                    "List exact verification commands for the developer to run before pasting the next phase prompt."
                            ),
                    List.of(
                            "Do NOT assume autonomous terminal execution, background agent loops, or live browser previews are available.",
                            "Do NOT assume external Copilot extensions, GitHub issue/PR permissions, or remote secrets are accessible."
                    )
            );
            case WINDSURF, CHATGPT, GENERIC, OTHER -> new ToolCustomizationProfile(
                    tool,
                    displayName,
                    mode,
                    mode == PromptDeliveryMode.MASTER
                            ? List.of(
                                    "Follow portable, explicit step-by-step instructions naming exact file roles, inputs, outputs, and test commands.",
                                    "Deliver self-contained code and tests without relying on IDE-specific shortcuts or hidden context."
                            )
                            : List.of(
                                    "Implement ONLY this phase cleanly using self-contained code blocks or direct file edits, then pause for verification.",
                                    "Do not infer skipped requirements or jump ahead to later phases."
                            ),
                    List.of(
                            "Assume ZERO external plugins, automated terminal runners, live internet browsing, or preconfigured API keys unless supplied by the developer.",
                            "Require developer confirmation before touching infrastructure or external cloud accounts."
                    )
            );
        };
    }

    static String resolveDisplayName(DeveloperPreferences prefs) {
        if (prefs.preferredAiTool() == AiCodingTool.OTHER && prefs.customAiToolName() != null
                && !prefs.customAiToolName().isBlank()) {
            return prefs.customAiToolName().trim();
        }
        return switch (prefs.preferredAiTool()) {
            case ANTIGRAVITY -> "Google Antigravity";
            case CURSOR -> "Cursor";
            case CLAUDE_CODE -> "Claude Code";
            case CODEX -> "OpenAI Codex";
            case GITHUB_COPILOT -> "GitHub Copilot";
            case WINDSURF -> "Windsurf";
            case CHATGPT -> "ChatGPT";
            case GENERIC -> "Generic AI Coding Tool";
            case OTHER -> "Custom AI Coding Tool";
        };
    }

    static String compactToolHint(DeveloperPreferences prefs) {
        ToolCustomizationProfile profile = buildProfile(prefs, PromptDeliveryMode.PHASE_WISE);
        return profile.displayName() + " Rule: " + profile.executionGuidance().get(0)
                + " Guard: " + profile.doNotAssumeCapabilities().get(0);
    }
}
