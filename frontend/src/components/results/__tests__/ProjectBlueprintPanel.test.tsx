import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import type {
  CustomizedPromptResponse,
  Deliverable,
  DevelopmentBlueprintResponse,
  DraftBrief,
  ReadinessAssessment,
  SelectedCategoryTech,
} from '../../../api/types';
import { ProjectBlueprintPanel } from '../ProjectBlueprintPanel';

const SAMPLE_BRIEF: DraftBrief = {
  title: 'B2B Client Portal MVP',
  overview: 'Refined brief with verified login scope and open timeline.',
  inScope: ['Role-based login for Admin and Client users'],
  outOfScope: ['Native mobile apps'],
  timeline: '30 days (target launch date To be confirmed)',
  constraints: ['Stateless architecture'],
  acceptanceCriteria: ['Login flow verified with integration tests'],
};

const SAMPLE_DELIVERABLES: Deliverable[] = [
  {
    id: 'DEL-1',
    description: 'Role-based authentication module',
    source: 'role-based login',
    confirmed: true,
    userAdded: false,
  },
  {
    id: 'DEL-2',
    description: 'Admin analytics export',
    source: null,
    confirmed: false,
    userAdded: true,
  },
];

const SAMPLE_TECH: SelectedCategoryTech[] = [
  {
    category: 'FRONTEND',
    selectionSource: 'RECOMMENDED',
    technologyName: 'React + TypeScript',
    userApproved: true,
  },
  {
    category: 'BACKEND',
    selectionSource: 'ALTERNATIVE',
    technologyName: 'Spring Boot (Java 21)',
    userApproved: false,
  },
];

const SAMPLE_READINESS: ReadinessAssessment = {
  scope: 'READY',
  deliverables: 'READY',
  timeline: 'NEEDS_CLARIFICATION',
  responsibilities: 'MISSING',
  constraints: 'READY',
  acceptanceCriteria: 'NEEDS_CLARIFICATION',
  reasons: {
    scope: 'Core login scope is confirmed.',
    deliverables: 'Deliverables checklist has 1 confirmed item.',
    timeline: 'Calendar launch date still needs confirmation.',
    responsibilities: 'Hosting ownership missing.',
    constraints: 'Stateless design constraint captured.',
    acceptanceCriteria: 'Formal sign-off criteria still pending.',
  },
};

const SAMPLE_BLUEPRINT: DevelopmentBlueprintResponse = {
  projectTitle: 'B2B Client Portal MVP',
  blueprintSummary:
    'Stateless modular React + Spring Boot build derived strictly from verified requirements.',
  architecture: {
    style: 'Modular Monolith',
    rationale: 'Keeps frontend and API decoupled without extra infra.',
    layerTechnologies: {
      FRONTEND: 'React + TypeScript',
      BACKEND: 'Spring Boot (Java 21)',
    },
    approvedTechnicalDecisions: [
      {
        category: 'FRONTEND',
        selectionSource: 'RECOMMENDED',
        selectedTechnology: 'React + TypeScript',
        decisionStatusLabel: 'User Approved',
        userApproved: true,
      },
    ],
    unapprovedTechnicalSelections: [
      {
        category: 'BACKEND',
        selectionSource: 'ALTERNATIVE',
        selectedTechnology: 'Spring Boot (Java 21)',
        decisionStatusLabel: 'Pending User Approval',
        userApproved: false,
      },
    ],
    outOfScopeGuardrails: ['Native mobile apps'],
  },
  modules: [
    {
      id: 'MOD-AUTH',
      name: 'Authentication Module',
      responsibility: 'Handles Admin and Client login.',
      groundedSourceIds: ['REQ-1'],
      dependentOpenDecisions: [],
    },
  ],
  workflows: [
    {
      id: 'WF-LOGIN',
      name: 'User Sign-In',
      trigger: 'User submits credentials',
      steps: ['Validate input', 'Issue session'],
      relatedModuleIds: ['MOD-AUTH'],
      openDecisionGates: [],
    },
  ],
  dataRequirements: {
    storageMode: 'Stateless / In-memory MVP',
    confirmedDataEntities: ['UserAccount'],
    stateAndRetentionNotes: ['No unrequested database persistence.'],
    unresolvedDataDecisions: [],
  },
  security: {
    selectedSecurityApproach: 'Role-based access guards',
    baselineControls: ['Input validation', 'CSRF protection'],
    unresolvedSecurityDecisions: [],
  },
  testing: {
    selectedTestingApproach: 'Vitest + JUnit 5',
    testPlans: [
      {
        suiteName: 'Auth Integration Tests',
        targetLayer: 'BACKEND',
        focusAreas: ['Role authorization'],
      },
    ],
    acceptanceChecks: ['Confirmed role login works'],
  },
  unresolvedDecisions: [
    {
      id: 'UNRES-1',
      sourceId: 'REQ-TIMELINE',
      category: 'Timeline',
      description: 'Exact calendar launch date not confirmed.',
      priority: 'HIGH',
      handlingInstruction: 'Keep launch schedule configurable; do not hardcode date.',
    },
  ],
  provenanceBoundaryNote:
    'Developer stack selections remain distinct from client-confirmed requirements.',
};

const SAMPLE_MASTER_PROMPT: CustomizedPromptResponse = {
  deliveryMode: 'MASTER',
  toolProfile: {
    tool: 'ANTIGRAVITY',
    displayName: 'Google Antigravity',
    deliveryMode: 'MASTER',
    executionGuidance: ['Verify tests after every phase.'],
    doNotAssumeCapabilities: ['Do not assume external hosting credentials.'],
  },
  masterPrompt: {
    title: 'Master Build Prompt — B2B Client Portal MVP',
    targetAiTool: 'ANTIGRAVITY',
    targetMode: 'MASTER',
    promptMarkdown: '# Build B2B Client Portal MVP\nImplement role-based login.',
    includedConfirmedFeatures: ['Role-based login'],
    excludedUnapprovedItems: ['Native mobile apps'],
    labeledUnresolvedDecisions: ['[UNRESOLVED] Calendar launch date'],
    activeGuardrails: ['Do not invent excluded features'],
    readinessWarning: 'Timeline and hosting ownership remain open.',
  },
  phaseWisePrompts: null,
};

const SAMPLE_PHASED_PROMPT: CustomizedPromptResponse = {
  deliveryMode: 'PHASE_WISE',
  toolProfile: {
    tool: 'ANTIGRAVITY',
    displayName: 'Google Antigravity',
    deliveryMode: 'PHASE_WISE',
    executionGuidance: ['Stop after each phase verification.'],
    doNotAssumeCapabilities: ['Do not assume live DB without confirmation.'],
  },
  masterPrompt: null,
  phaseWisePrompts: {
    title: 'Sequential Phased Prompts — B2B Client Portal MVP',
    targetAiTool: 'ANTIGRAVITY',
    sharedContextDigest: 'React + Spring Boot modular monolith MVP.',
    excludedUnapprovedItems: ['Native mobile apps'],
    unresolvedDecisionsToConfirmBeforeBuild: ['Calendar launch date'],
    prompts: [
      {
        sequenceNumber: 1,
        phaseId: 'PHASE-1',
        phaseTitle: 'Backend Auth API',
        dependsOnPhaseIds: [],
        phaseObjective: 'Build role-based login endpoint.',
        implementationScope: ['Auth controller'],
        requiredTechnologies: ['Spring Boot (Java 21)'],
        verificationSteps: ['Run JUnit controller tests'],
        stopInstruction: 'Stop after Phase 1 verification passes.',
        promptText: 'Phase 1: Implement Backend Auth API and stop.',
      },
      {
        sequenceNumber: 2,
        phaseId: 'PHASE-2',
        phaseTitle: 'Frontend Portal Login UI',
        dependsOnPhaseIds: ['PHASE-1'],
        phaseObjective: 'Connect login form UI.',
        implementationScope: ['Login screen'],
        requiredTechnologies: ['React + TypeScript'],
        verificationSteps: ['Run Vitest UI tests'],
        stopInstruction: 'Stop after Phase 2 verification passes.',
        promptText: 'Phase 2: Implement Frontend Portal Login UI and stop.',
      },
    ],
  },
};

describe('ProjectBlueprintPanel', () => {
  it('displays refined brief, deliverables, selected technologies, readiness, and unresolved decisions with individual copy buttons', async () => {
    const user = userEvent.setup();
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, 'clipboard', {
      value: { writeText },
      configurable: true,
    });

    render(
      <ProjectBlueprintPanel
        brief={SAMPLE_BRIEF}
        deliverables={SAMPLE_DELIVERABLES}
        readiness={SAMPLE_READINESS}
        selectedTechnologies={SAMPLE_TECH}
        selectedPaymentGateway="Razorpay"
        blueprint={SAMPLE_BLUEPRINT}
        masterPromptResponse={SAMPLE_MASTER_PROMPT}
        phasedPromptResponse={SAMPLE_PHASED_PROMPT}
      />,
    );

    expect(
      screen.getByText('Final Project Blueprint: B2B Client Portal MVP'),
    ).toBeInTheDocument();
    expect(screen.getByText('67% Readiness')).toBeInTheDocument();
    expect(screen.getByText('1 Unresolved')).toBeInTheDocument();

    // Refined brief, deliverables, selected technologies, readiness
    expect(
      screen.getByText('Role-based login for Admin and Client users'),
    ).toBeInTheDocument();
    expect(
      screen.getByText('Role-based authentication module'),
    ).toBeInTheDocument();
    expect(screen.getByText('React + TypeScript')).toBeInTheDocument();
    expect(screen.getByText('Spring Boot (Java 21)')).toBeInTheDocument();
    expect(screen.getByText('Razorpay')).toBeInTheDocument();
    expect(
      screen.getByText('Calendar launch date still needs confirmation.'),
    ).toBeInTheDocument();

    // Unresolved decisions prominently shown
    expect(
      screen.getByRole('heading', { name: 'Unresolved Decisions' }),
    ).toBeInTheDocument();
    expect(
      screen.getByText('Exact calendar launch date not confirmed.'),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        'Keep launch schedule configurable; do not hardcode date.',
      ),
    ).toBeInTheDocument();

    // Individual copy buttons work cleanly
    await user.click(
      screen.getByRole('button', { name: 'Copy Refined Brief' }),
    );
    await waitFor(() => {
      expect(
        screen.getByRole('button', { name: 'Copied Refined Brief' }),
      ).toBeInTheDocument();
    });
    expect(writeText).toHaveBeenLastCalledWith(
      expect.stringContaining('# B2B Client Portal MVP'),
    );

    await user.click(
      screen.getByRole('button', { name: 'Copy Deliverables' }),
    );
    expect(writeText).toHaveBeenLastCalledWith(
      expect.stringContaining('- [x] Role-based authentication module'),
    );

    await user.click(
      screen.getByRole('button', { name: 'Copy Selected Tech' }),
    );
    expect(writeText).toHaveBeenLastCalledWith(
      expect.stringContaining('PAYMENT_GATEWAY: Razorpay'),
    );

    await user.click(
      screen.getByRole('button', { name: 'Copy Unresolved Decisions' }),
    );
    expect(writeText).toHaveBeenLastCalledWith(
      expect.stringContaining('Exact calendar launch date not confirmed.'),
    );
  });

  it('supports editing and individual copy controls across Master Prompt and Phase-Wise Prompt views', async () => {
    const user = userEvent.setup();
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, 'clipboard', {
      value: { writeText },
      configurable: true,
    });
    const onRequestPromptMode = vi.fn();

    render(
      <ProjectBlueprintPanel
        brief={SAMPLE_BRIEF}
        deliverables={SAMPLE_DELIVERABLES}
        readiness={SAMPLE_READINESS}
        selectedTechnologies={SAMPLE_TECH}
        blueprint={SAMPLE_BLUEPRINT}
        masterPromptResponse={SAMPLE_MASTER_PROMPT}
        phasedPromptResponse={SAMPLE_PHASED_PROMPT}
        onRequestPromptMode={onRequestPromptMode}
      />,
    );

    // Master prompt edit + copy + reset
    const masterEditor = screen.getByLabelText('Master prompt editor');
    await user.clear(masterEditor);
    await user.type(masterEditor, 'Edited custom master prompt content');
    expect(screen.getByText('Human Edited')).toBeInTheDocument();

    await user.click(
      screen.getByRole('button', { name: 'Copy Master Prompt' }),
    );
    await waitFor(() => {
      expect(
        screen.getByRole('button', { name: 'Copied Master Prompt' }),
      ).toBeInTheDocument();
    });
    expect(writeText).toHaveBeenLastCalledWith(
      'Edited custom master prompt content',
    );

    await user.click(
      screen.getByRole('button', { name: 'Reset Master Prompt' }),
    );
    expect(masterEditor).toHaveValue(
      '# Build B2B Client Portal MVP\nImplement role-based login.',
    );

    // Switch to Phase-Wise Prompts view
    await user.click(
      screen.getByRole('button', { name: 'Phase-Wise Prompts' }),
    );
    expect(screen.getByText('Phase 1')).toBeInTheDocument();
    expect(screen.getByText('Phase 2')).toBeInTheDocument();

    await user.click(
      screen.getByRole('button', { name: 'Copy Shared Context' }),
    );
    expect(writeText).toHaveBeenLastCalledWith(
      'React + Spring Boot modular monolith MVP.',
    );

    const phase1Editor = screen.getByLabelText(
      'Prompt text for Phase 1: Backend Auth API',
    );
    await user.clear(phase1Editor);
    await user.type(phase1Editor, 'Custom edited Phase 1 prompt');

    await user.click(
      screen.getByRole('button', { name: 'Copy Phase 1 Prompt' }),
    );
    await waitFor(() => {
      expect(
        screen.getByRole('button', { name: 'Copied Phase 1' }),
      ).toBeInTheDocument();
    });
    expect(writeText).toHaveBeenLastCalledWith('Custom edited Phase 1 prompt');

    await user.click(
      screen.getByRole('button', { name: 'Copy Phase 2 Prompt' }),
    );
    expect(writeText).toHaveBeenLastCalledWith(
      'Phase 2: Implement Frontend Portal Login UI and stop.',
    );

    // Switching AI tool invokes callback
    await user.selectOptions(
      screen.getByLabelText('Target AI Coding Tool'),
      'CURSOR',
    );
    expect(onRequestPromptMode).toHaveBeenCalledWith('PHASE_WISE', 'CURSOR');
  });

  it('distinguishes draft preview blockers and blocked phases from development-ready prompts', async () => {
    const user = userEvent.setup();

    const blockedPhasedResponse: CustomizedPromptResponse = {
      deliveryMode: 'PHASE_WISE',
      toolProfile: {
        tool: 'ANTIGRAVITY',
        displayName: 'Google Antigravity',
        deliveryMode: 'PHASE_WISE',
        executionGuidance: ['Stop after each phase.'],
        doNotAssumeCapabilities: ['No live credentials assumed.'],
      },
      masterPrompt: {
        title: '[Draft Preview] Storefront Master Prompt',
        targetAiTool: 'ANTIGRAVITY',
        targetMode: 'MASTER',
        promptMarkdown: '# Draft Preview Prompt',
        includedConfirmedFeatures: ['Storefront catalog'],
        excludedUnapprovedItems: [],
        labeledUnresolvedDecisions: ['[UNRESOLVED | HIGH] Payment gateway'],
        activeGuardrails: ['Do not hardcode keys'],
        readinessWarning: 'Draft Preview Only — 1 critical blocker and 1 pending stack approval remain.',
        promptReadinessStatus: 'DRAFT_PREVIEW',
        draftPreview: true,
        criticalBlockers: ['Payment Processing: Payment gateway provider decision'],
        pendingStackApprovals: ['TESTING: Vitest + JUnit 5 (Pending User Approval)'],
      },
      phaseWisePrompts: {
        title: '[Draft Preview] Storefront — Sequential Build Prompts',
        targetAiTool: 'ANTIGRAVITY',
        sharedContextDigest: 'Storefront | Readiness: DRAFT PREVIEW',
        excludedUnapprovedItems: [],
        unresolvedDecisionsToConfirmBeforeBuild: ['Payment gateway provider decision'],
        promptReadinessStatus: 'DRAFT_PREVIEW',
        draftPreview: true,
        criticalBlockers: ['Payment Processing: Payment gateway provider decision'],
        pendingStackApprovals: ['TESTING: Vitest + JUnit 5 (Pending User Approval)'],
        readinessSummary: 'Draft Preview Only — 1 critical decision blocker(s) and 1 pending stack approval(s) block 1 implementation phase(s).',
        prompts: [
          {
            sequenceNumber: 1,
            phaseId: 'PHASE-1',
            phaseTitle: 'Project Skeleton',
            dependsOnPhaseIds: [],
            phaseObjective: 'Create repo skeleton.',
            implementationScope: ['Health check endpoint'],
            requiredTechnologies: ['Spring Boot'],
            verificationSteps: ['Verify health returns 200'],
            stopInstruction: 'Stop after Phase 1.',
            promptText: 'Phase 1 scaffolding text.',
            blocked: false,
            blockingReasons: [],
          },
          {
            sequenceNumber: 2,
            phaseId: 'PHASE-2',
            phaseTitle: 'Checkout & Payment Integration',
            dependsOnPhaseIds: ['PHASE-1'],
            phaseObjective: 'Configure payment gateway boundaries.',
            implementationScope: ['Payment gateway adapter'],
            requiredTechnologies: ['Spring Boot'],
            verificationSteps: ['Run payment adapter tests'],
            stopInstruction: 'Stop after Phase 2.',
            promptText: 'Status: BLOCKED — Resolve payment gateway before build.',
            blocked: true,
            blockingReasons: [
              'Critical blocker [Payment Processing]: Payment gateway provider decision',
            ],
          },
        ],
      },
    };

    const { rerender } = render(
      <ProjectBlueprintPanel
        brief={SAMPLE_BRIEF}
        deliverables={SAMPLE_DELIVERABLES}
        readiness={SAMPLE_READINESS}
        selectedTechnologies={SAMPLE_TECH}
        blueprint={SAMPLE_BLUEPRINT}
        masterPromptResponse={blockedPhasedResponse}
        phasedPromptResponse={blockedPhasedResponse}
      />,
    );

    // Master preview clearly displays Draft Preview — Not Development-Ready + blocker callout
    expect(
      screen.getByText('Draft Preview — Not Development-Ready'),
    ).toBeInTheDocument();
    expect(
      screen.getByText('Payment Processing: Payment gateway provider decision'),
    ).toBeInTheDocument();
    expect(
      screen.getByText('TESTING: Vitest + JUnit 5 (Pending User Approval)'),
    ).toBeInTheDocument();
    expect(screen.queryByText('Development-Ready')).not.toBeInTheDocument();

    // Switch to Phase-Wise Prompts -> Phase 1 is Unblocked Scaffolding (Draft), Phase 2 is Blocked Pending Blockers
    await user.click(
      screen.getByRole('button', { name: 'Phase-Wise Prompts' }),
    );
    expect(
      screen.getByText('Draft Preview — Blocked Phases'),
    ).toBeInTheDocument();
    expect(
      screen.getByText('Unblocked Scaffolding (Draft)'),
    ).toBeInTheDocument();
    expect(screen.getByText('Blocked Pending Blockers')).toBeInTheDocument();
    expect(
      screen.getByText(
        'Critical blocker [Payment Processing]: Payment gateway provider decision',
      ),
    ).toBeInTheDocument();

    // When blockers & stack approvals are cleared, Development-Ready + Ready to Execute appear
    const readyBlueprint: DevelopmentBlueprintResponse = {
      ...SAMPLE_BLUEPRINT,
      architecture: {
        ...SAMPLE_BLUEPRINT.architecture,
        unapprovedTechnicalSelections: [],
      },
      unresolvedDecisions: [],
    };
    const readyResponse: CustomizedPromptResponse = {
      ...blockedPhasedResponse,
      masterPrompt: {
        ...blockedPhasedResponse.masterPrompt!,
        title: 'Storefront Master Prompt',
        readinessWarning: null,
        promptReadinessStatus: 'DEVELOPMENT_READY',
        draftPreview: false,
        criticalBlockers: [],
        pendingStackApprovals: [],
      },
      phaseWisePrompts: {
        ...blockedPhasedResponse.phaseWisePrompts!,
        title: 'Storefront — Sequential Build Prompts',
        unresolvedDecisionsToConfirmBeforeBuild: [],
        promptReadinessStatus: 'DEVELOPMENT_READY',
        draftPreview: false,
        criticalBlockers: [],
        pendingStackApprovals: [],
        readinessSummary: 'Development-Ready: All critical decisions are resolved and all required technology stack choices are approved.',
        prompts: blockedPhasedResponse.phaseWisePrompts!.prompts.map((p) => ({
          ...p,
          blocked: false,
          blockingReasons: [],
        })),
      },
    };

    rerender(
      <ProjectBlueprintPanel
        brief={SAMPLE_BRIEF}
        deliverables={SAMPLE_DELIVERABLES}
        readiness={SAMPLE_READINESS}
        selectedTechnologies={SAMPLE_TECH.map((s) => ({ ...s, userApproved: true }))}
        blueprint={readyBlueprint}
        masterPromptResponse={readyResponse}
        phasedPromptResponse={readyResponse}
      />,
    );

    expect(screen.getAllByText('Development-Ready').length).toBeGreaterThan(0);
    await user.click(
      screen.getByRole('button', { name: 'Phase-Wise Prompts' }),
    );
    expect(screen.getAllByText('Ready to Execute')).toHaveLength(2);
    expect(
      screen.queryByText('Blocked Pending Blockers'),
    ).not.toBeInTheDocument();
  });
});
