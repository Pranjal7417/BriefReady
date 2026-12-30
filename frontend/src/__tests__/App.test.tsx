import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '../App';
import * as briefsApi from '../api/briefs';
import * as healthApi from '../api/health';
import type { BriefAnalysisResponse } from '../api/types';

vi.mock('../api/health', () => ({
  fetchBackendHealth: vi.fn(),
}));

vi.mock('../api/briefs', () => ({
  analyzeBrief: vi.fn(),
  generateQuestionnaire: vi.fn().mockResolvedValue({
    originalRequest: '',
    questionnaire: {
      id: 'QNR-DEFAULT',
      title: 'Project Clarification Questionnaire',
      questions: [],
    },
    preservedEvidence: [],
  }),
}));

const SAMPLE_ANALYSIS_RESPONSE: BriefAnalysisResponse = {
  originalRequest:
    'Build a client portal with role-based login and PDF invoice uploads by June 15.',
  confirmedRequirements: [
    {
      id: 'REQ-1',
      category: 'Features',
      description: 'Role-based login and PDF invoice uploads',
      classification: 'CONFIRMED',
      evidence: 'role-based login and PDF invoice uploads',
      explanation: 'Explicitly requested.',
    },
  ],
  unclearRequirements: [
    {
      id: 'REQ-2',
      category: 'Features',
      description: 'Automated reminders',
      classification: 'UNCLEAR',
      evidence: 'client portal',
      explanation: 'Needs trigger details.',
    },
  ],
  missingDecisions: [
    {
      id: 'REQ-3',
      category: 'Acceptance Criteria',
      description: 'UAT sign-off rules',
      classification: 'MISSING',
      evidence: null,
      explanation: 'Not specified.',
    },
  ],
  evidence: [],
  deliverables: [
    {
      id: 'DEL-1',
      description: 'Client portal web app',
      source: 'client portal',
      confirmed: true,
      userAdded: false,
    },
  ],
  clarificationQuestions: [
    {
      id: 'Q-1',
      question: 'What acceptance criteria are required?',
      priority: 'HIGH',
      reason: 'Missing acceptance criteria.',
    },
  ],
  draftBrief: {
    title: 'Client Portal MVP',
    overview: 'Validated 1 confirmed requirement(s).',
    inScope: ['Role-based login and PDF invoice uploads'],
    outOfScope: [],
    timeline: 'By June 15',
    constraints: ['To be confirmed'],
    acceptanceCriteria: ['To be confirmed: UAT sign-off rules'],
  },
  contradictions: [],
  readinessAssessment: {
    scope: 'NEEDS_CLARIFICATION',
    deliverables: 'READY',
    timeline: 'READY',
    responsibilities: 'MISSING',
    constraints: 'MISSING',
    acceptanceCriteria: 'MISSING',
  },
};

describe('App backend health connectivity and brief analysis', () => {
  beforeEach(() => {
    vi.resetAllMocks();
  });

  it('displays compact service status and Demo Mode or Live AI indicator based on health aiMode', async () => {
    const user = userEvent.setup();
    let resolveHealth!: (value: {
      status: string;
      service: string;
      version: string;
      environment: string;
      timestamp: string;
      aiMode?: 'DEMO' | 'LIVE' | 'LIVE_UNCONFIGURED' | 'UNKNOWN';
    }) => void;

    vi.mocked(healthApi.fetchBackendHealth).mockImplementation(
      () =>
        new Promise((resolve) => {
          resolveHealth = resolve;
        }),
    );

    render(<App />);

    expect(screen.getByRole('status')).toHaveTextContent(/Checking Status/i);

    resolveHealth({
      status: 'UP',
      service: 'BriefReady',
      version: '0.1.0',
      environment: 'local',
      timestamp: '2026-12-26T08:30:00Z',
      aiMode: 'DEMO',
    });

    await waitFor(() => {
      expect(screen.getByText('Service Online')).toBeInTheDocument();
    });
    expect(screen.getByText('Demo Mode')).toBeInTheDocument();
    expect(screen.queryByText(/localhost:8080/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/POST \/api\/v1/i)).not.toBeInTheDocument();

    vi.mocked(healthApi.fetchBackendHealth).mockResolvedValueOnce({
      status: 'UP',
      service: 'BriefReady',
      version: '0.1.0',
      environment: 'production',
      timestamp: '2026-12-26T08:35:00Z',
      aiMode: 'LIVE',
    });

    await user.click(
      screen.getByRole('button', { name: 'Refresh service status' }),
    );
    await waitFor(() => {
      expect(screen.getByText('Live AI')).toBeInTheDocument();
    });
  });

  it('displays compact offline indicator and retries service health check', async () => {
    const user = userEvent.setup();

    vi.mocked(healthApi.fetchBackendHealth)
      .mockRejectedValueOnce(new Error('Network Error'))
      .mockResolvedValueOnce({
        status: 'UP',
        service: 'BriefReady',
        version: '0.1.0',
        environment: 'local',
        timestamp: '2026-12-26T08:31:00Z',
        aiMode: 'LIVE',
      });

    render(<App />);

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(
        'Service temporarily unreachable',
      );
    });
    expect(screen.getByText('Service Offline')).toBeInTheDocument();

    await user.click(
      screen.getAllByRole('button', { name: 'Retry Connection' })[0],
    );

    await waitFor(() => {
      expect(screen.getByText('Service Online')).toBeInTheDocument();
    });
    expect(screen.getByText('Live AI')).toBeInTheDocument();
    expect(healthApi.fetchBackendHealth).toHaveBeenCalledTimes(2);
  });

  it('populates sample request, submits analysis, navigates seven-step guided workflow, and supports reset', async () => {
    const user = userEvent.setup();

    vi.mocked(healthApi.fetchBackendHealth).mockResolvedValue({
      status: 'UP',
      service: 'BriefReady',
      version: '0.1.0',
      environment: 'local',
      timestamp: '2026-12-27T08:15:00Z',
      aiMode: 'DEMO',
    });

    let resolveAnalyze!: (value: BriefAnalysisResponse) => void;
    vi.mocked(briefsApi.analyzeBrief).mockImplementation(
      () =>
        new Promise((resolve) => {
          resolveAnalyze = resolve;
        }),
    );

    render(<App />);

    await waitFor(() => {
      expect(screen.getByText('Service Online')).toBeInTheDocument();
    });

    const input = screen.getByLabelText('Client Request Input');
    await user.click(
      screen.getByRole('button', { name: 'Load Sample Request' }),
    );
    expect((input as HTMLTextAreaElement).value.length).toBeGreaterThan(100);

    await user.clear(input);
    await user.type(
      input,
      'Build a client portal with role-based login and PDF invoice uploads by June 15.',
    );
    await user.click(
      screen.getByRole('button', { name: 'Analyze Client Request' }),
    );

    expect(briefsApi.analyzeBrief).toHaveBeenCalledWith(
      'Build a client portal with role-based login and PDF invoice uploads by June 15.',
      expect.any(AbortSignal),
    );
    expect(
      screen.getByText(/Analyzing client request and verifying source evidence/i),
    ).toBeInTheDocument();
    expect(
      screen.getByRole('button', { name: 'Analyzing Request...' }),
    ).toBeDisabled();

    resolveAnalyze(SAMPLE_ANALYSIS_RESPONSE);

    await waitFor(() => {
      expect(
        screen.getByRole('heading', { name: 'Brief Analysis Results' }),
      ).toBeInTheDocument();
    });

    expect(screen.getByText('Confirmed: 1')).toBeInTheDocument();
    expect(screen.getByText('Unclear: 1')).toBeInTheDocument();
    expect(screen.getByText('Missing: 1')).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { name: 'Step 1: Confirmed Requirements' }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { name: 'Confirmed Requirements' }),
    ).toBeInTheDocument();

    await user.click(
      screen.getByRole('button', { name: /3\. Interactive Questionnaire/i }),
    );
    expect(
      screen.getByRole('heading', { name: 'Clarification Questions' }),
    ).toBeInTheDocument();

    await user.click(
      screen.getByRole('button', { name: /6\. Final Brief & Readiness/i }),
    );
    expect(
      screen.getByRole('heading', { name: 'Deliverables Checklist' }),
    ).toBeInTheDocument();
    expect(screen.getByText('Client Portal MVP')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Reset Analysis' }));
    expect(
      screen.queryByRole('heading', { name: 'Brief Analysis Results' }),
    ).not.toBeInTheDocument();

    expect(input).toHaveValue(
      'Build a client portal with role-based login and PDF invoice uploads by June 15.',
    );
    await user.click(screen.getByRole('button', { name: 'Clear Input' }));
    expect(input).toHaveValue('');
    expect(
      screen.getByRole('button', { name: 'Analyze Client Request' }),
    ).toBeDisabled();
  });

  it('clears all workflow completion progress and step state when starting a new analysis without manual reset', async () => {
    const user = userEvent.setup();

    const firstAnalysis: BriefAnalysisResponse = {
      ...SAMPLE_ANALYSIS_RESPONSE,
      draftBrief: {
        ...SAMPLE_ANALYSIS_RESPONSE.draftBrief,
        title: 'First Project Brief',
      },
    };
    const secondAnalysis: BriefAnalysisResponse = {
      ...SAMPLE_ANALYSIS_RESPONSE,
      originalRequest:
        'Build a second simple marketing brochure site with contact form.',
      draftBrief: {
        ...SAMPLE_ANALYSIS_RESPONSE.draftBrief,
        title: 'Second Project Brief',
      },
    };

    vi.mocked(healthApi.fetchBackendHealth).mockResolvedValue({
      status: 'UP',
      service: 'BriefReady',
      version: '0.1.0',
      environment: 'local',
      timestamp: '2026-12-27T08:15:00Z',
      aiMode: 'LIVE',
    });
    vi.mocked(briefsApi.analyzeBrief)
      .mockResolvedValueOnce(firstAnalysis)
      .mockResolvedValueOnce(secondAnalysis);

    render(<App />);

    const input = screen.getByLabelText('Client Request Input');
    await user.type(input, firstAnalysis.originalRequest);
    await user.click(
      screen.getByRole('button', { name: 'Analyze Client Request' }),
    );

    await waitFor(() => {
      expect(screen.getByText('0 / 7 Steps Completed')).toBeInTheDocument();
    });

    // Complete Step 1 and advance to Step 2
    await user.click(
      screen.getByRole('button', { name: /Next Step: Gaps & Conflicts/i }),
    );
    expect(screen.getByText('Viewing Step 2 of 7')).toBeInTheDocument();
    expect(screen.getByText('1 / 7 Steps Completed')).toBeInTheDocument();

    // Start a brand new analysis directly without clicking Reset Analysis first
    await user.clear(input);
    await user.type(input, secondAnalysis.originalRequest);
    await user.click(
      screen.getByRole('button', { name: 'Analyze Client Request' }),
    );

    await waitFor(() => {
      expect(screen.getByText('Viewing Step 1 of 7')).toBeInTheDocument();
    });
    expect(screen.getByText('0 / 7 Steps Completed')).toBeInTheDocument();
    expect(screen.getByText('0% Complete')).toBeInTheDocument();
  });

  it('displays validation or API error state and supports retry', async () => {
    const user = userEvent.setup();

    vi.mocked(healthApi.fetchBackendHealth).mockResolvedValue({
      status: 'UP',
      service: 'BriefReady',
      version: '0.1.0',
      environment: 'local',
      timestamp: '2026-12-27T08:15:00Z',
      aiMode: 'LIVE',
    });

    vi.mocked(briefsApi.analyzeBrief)
      .mockRejectedValueOnce(
        new Error('AI analysis service is temporarily unavailable.'),
      )
      .mockResolvedValueOnce(SAMPLE_ANALYSIS_RESPONSE);

    render(<App />);

    await waitFor(() => {
      expect(screen.getByText('Service Online')).toBeInTheDocument();
    });

    const input = screen.getByLabelText('Client Request Input');
    await user.type(input, 'Too short');
    await user.click(
      screen.getByRole('button', { name: 'Analyze Client Request' }),
    );

    expect(screen.getByRole('alert')).toHaveTextContent(
      /between 10 and 20000 characters/i,
    );
    expect(briefsApi.analyzeBrief).not.toHaveBeenCalled();

    await user.clear(input);
    await user.type(
      input,
      'Build a client portal with role-based login and PDF invoice uploads by June 15.',
    );
    await user.click(
      screen.getByRole('button', { name: 'Analyze Client Request' }),
    );

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(
        'AI analysis service is temporarily unavailable.',
      );
    });

    await user.click(screen.getByRole('button', { name: 'Retry Analysis' }));

    await waitFor(() => {
      expect(
        screen.getByRole('heading', { name: 'Step 1: Confirmed Requirements' }),
      ).toBeInTheDocument();
    });
    expect(briefsApi.analyzeBrief).toHaveBeenCalledTimes(2);
  });
});
