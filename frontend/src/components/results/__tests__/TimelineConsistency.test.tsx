import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import * as briefsApi from '../../../api/briefs';
import type {
  BriefAnalysisResponse,
  CustomizedPromptResponse,
  DevelopmentBlueprintResponse,
  TechGuidanceResponse,
} from '../../../api/types';
import { BriefResultsView } from '../BriefResultsView';

vi.mock('../../../api/briefs', () => ({
  analyzeBrief: vi.fn(),
  generateQuestionnaire: vi.fn(),
  validateQuestionnaireAnswers: vi.fn(),
  refineBrief: vi.fn(),
  generateTechGuidance: vi.fn(),
  validateTechStack: vi.fn(),
  generateBlueprint: vi.fn(),
  generateCustomizedPrompts: vi.fn(),
}));

const FIFTEEN_DAY_ANALYSIS: BriefAnalysisResponse = {
  originalRequest: 'Build a modern e-commerce website in 15 days.',
  confirmedRequirements: [
    {
      id: 'REQ-1',
      category: 'Project Type',
      description: 'E-commerce website',
      classification: 'CONFIRMED',
      evidence: 'e-commerce website',
      explanation: 'Confirmed scope.',
    },
    {
      id: 'REQ-2',
      category: 'Dates & Deadlines',
      description: '15-day duration',
      classification: 'CONFIRMED',
      evidence: '15 days',
      explanation: 'Confirmed duration.',
    },
  ],
  unclearRequirements: [],
  missingDecisions: [],
  evidence: [],
  deliverables: [
    {
      id: 'DEL-1',
      description: 'E-commerce website',
      source: 'e-commerce website',
      confirmed: true,
      userAdded: false,
    },
  ],
  clarificationQuestions: [],
  draftBrief: {
    title: 'E-Commerce Website MVP',
    overview: '15-day storefront delivery.',
    inScope: ['E-commerce website'],
    outOfScope: [],
    timeline: '15-day duration (To be confirmed: Start date and deadline details)',
    constraints: [],
    acceptanceCriteria: ['Checkout passes end-to-end tests'],
  },
  contradictions: [],
  readinessAssessment: {
    scope: 'READY',
    deliverables: 'READY',
    timeline: 'NEEDS_CLARIFICATION',
    responsibilities: 'READY',
    constraints: 'READY',
    acceptanceCriteria: 'READY',
  },
};

const SYNCED_GUIDANCE: TechGuidanceResponse = {
  advisoryDisclaimer: 'Advisory only.',
  architectureOverview: 'Single modular app targeting 15 days.',
  recommendations: [
    {
      category: 'FRONTEND',
      recommendedChoice: 'React + TypeScript + Vite',
      rationale: 'Fits 15-day schedule.',
      alternatives: [],
      avoidedTechnologies: [],
      groundedBriefReferences: ['REQ-1'],
    },
  ],
  unnecessaryTechnologiesAvoided: [],
  unresolvedBriefBlockers: [],
  technologyExplanations: [],
  paymentGuidance: null,
};

const SYNCED_BLUEPRINT: DevelopmentBlueprintResponse = {
  projectTitle: 'E-Commerce Website MVP',
  blueprintSummary: 'Grounded blueprint targeting 15 days.',
  architecture: {
    style: 'Modular Monolith',
    rationale: 'Delivery within 15 days.',
    layerTechnologies: { FRONTEND: 'React + TypeScript + Vite' },
    approvedTechnicalDecisions: [],
    unapprovedTechnicalSelections: [],
    outOfScopeGuardrails: [],
  },
  modules: [],
  workflows: [],
  dataRequirements: {
    storageMode: 'Managed PostgreSQL',
    confirmedDataEntities: [],
    stateAndRetentionNotes: ['Target schedule reference: 15-day duration'],
    unresolvedDataDecisions: [],
  },
  security: {
    selectedSecurityApproach: 'HTTPS + Validation',
    baselineControls: [],
    unresolvedSecurityDecisions: [],
  },
  testing: {
    selectedTestingApproach: 'Vitest + JUnit 5',
    testPlans: [],
    acceptanceChecks: [],
  },
  unresolvedDecisions: [],
  provenanceBoundaryNote: 'Never invent requirements.',
};

const SYNCED_MASTER_PROMPT: CustomizedPromptResponse = {
  deliveryMode: 'MASTER',
  toolProfile: {
    tool: 'ANTIGRAVITY',
    displayName: 'Google Antigravity',
    deliveryMode: 'MASTER',
    executionGuidance: ['Verify local tests.'],
    doNotAssumeCapabilities: ['No external plugins assumed.'],
  },
  masterPrompt: {
    title: 'Master Prompt',
    targetAiTool: 'ANTIGRAVITY',
    targetMode: 'MASTER',
    promptMarkdown: 'Delivery Timeline Constraint: 15 days (confirmed client duration)',
    includedConfirmedFeatures: ['E-commerce website'],
    excludedUnapprovedItems: [],
    labeledUnresolvedDecisions: [],
    activeGuardrails: [],
    readinessWarning: null,
  },
  phaseWisePrompts: null,
};

describe('Timeline consistency across Step 7 UI', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(briefsApi.generateTechGuidance).mockResolvedValue(SYNCED_GUIDANCE);
    vi.mocked(briefsApi.generateBlueprint).mockResolvedValue(SYNCED_BLUEPRINT);
    vi.mocked(briefsApi.generateCustomizedPrompts).mockResolvedValue(SYNCED_MASTER_PROMPT);
  });

  it('syncs Target Duration to confirmed 15 days across Step 4 Technology Selection and Step 7 Development Prompts', async () => {
    const user = userEvent.setup();
    render(<BriefResultsView analysis={FIFTEEN_DAY_ANALYSIS} />);

    await user.click(screen.getByRole('button', { name: /4\. Technology Selection/i }));

    const durationInput = screen.getByLabelText(/Target Duration \(Days\)/i) as HTMLInputElement;
    expect(durationInput.value).toBe('15');
    expect(screen.getByText(/Timeline synced with confirmed client duration:/i)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Get Tech Guidance/i }));
    await waitFor(() => {
      expect(briefsApi.generateTechGuidance).toHaveBeenCalledTimes(1);
    });
    expect(vi.mocked(briefsApi.generateTechGuidance).mock.calls[0][0].developerPreferences.developmentTimeline.durationDays).toBe(15);

    await user.click(screen.getByRole('button', { name: /7\. Development Prompts/i }));

    await user.click(screen.getByRole('button', { name: /Generate Blueprint & Prompts/i }));
    await waitFor(() => {
      expect(briefsApi.generateBlueprint).toHaveBeenCalledTimes(1);
      expect(briefsApi.generateCustomizedPrompts).toHaveBeenCalledTimes(1);
    });
    expect(vi.mocked(briefsApi.generateBlueprint).mock.calls[0][0].developerPreferences.developmentTimeline.durationDays).toBe(15);
    expect(vi.mocked(briefsApi.generateCustomizedPrompts).mock.calls[0][0].developerPreferences.developmentTimeline.durationDays).toBe(15);
  });

  it('flags conflicting duration edits for approval and restores confirmed 15 days cleanly', async () => {
    const user = userEvent.setup();
    render(<BriefResultsView analysis={FIFTEEN_DAY_ANALYSIS} />);

    await user.click(screen.getByRole('button', { name: /4\. Technology Selection/i }));

    const durationInput = screen.getByLabelText(/Target Duration \(Days\)/i) as HTMLInputElement;
    fireEvent.change(durationInput, { target: { value: '25' } });
    expect(durationInput.value).toBe('25');

    const alert = screen.getByRole('alert');
    expect(alert.textContent).toMatch(/Timeline conflict detected/i);
    expect(alert.textContent).toMatch(/25 days/i);
    expect(alert.textContent).toMatch(/15 days/i);
    expect(alert.textContent).toMatch(/approval required/i);

    await user.click(screen.getByRole('button', { name: /Use Confirmed 15 Days/i }));
    expect(durationInput.value).toBe('15');
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });
});
