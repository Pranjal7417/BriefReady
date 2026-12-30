import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import * as briefsApi from '../../../api/briefs';
import type { BriefAnalysisResponse } from '../../../api/types';
import { BriefResultsView } from '../BriefResultsView';

const COMPLETE_RESPONSE: BriefAnalysisResponse = {
  originalRequest:
    'Build a B2B client portal with role-based login, automated reminders, and launch by June 15.',
  confirmedRequirements: [
    {
      id: 'REQ-1',
      category: 'Features',
      description: 'Role-based login for Admin and Client users',
      classification: 'CONFIRMED',
      evidence: 'role-based login',
      explanation: 'Explicitly requested in the pasted email.',
    },
  ],
  unclearRequirements: [
    {
      id: 'REQ-2',
      category: 'Features',
      description: 'Automated reminders schedule',
      classification: 'UNCLEAR',
      evidence: 'automated reminders',
      explanation: 'Trigger rules and cadence are unspecified.',
    },
  ],
  missingDecisions: [
    {
      id: 'REQ-3',
      category: 'Acceptance Criteria',
      description: 'Formal UAT sign-off rules',
      classification: 'MISSING',
      evidence: null,
      explanation: 'Absent from client request.',
    },
  ],
  evidence: [
    {
      id: 'EV-1',
      quote: 'role-based login',
      verified: true,
      startOffset: 31,
      endOffset: 47,
      relatedRequirementIds: ['REQ-1'],
    },
    {
      id: 'EV-2',
      quote: 'unverified claim',
      verified: false,
      startOffset: null,
      endOffset: null,
      relatedRequirementIds: [],
    },
  ],
  deliverables: [
    {
      id: 'DEL-1',
      description: 'Client portal authentication module',
      source: 'role-based login',
      confirmed: true,
      userAdded: false,
    },
    {
      id: 'DEL-2',
      description: 'Reminder workflow',
      source: 'automated reminders',
      confirmed: false,
      userAdded: false,
    },
  ],
  clarificationQuestions: [
    {
      id: 'Q-1',
      question: 'What schedule should trigger automated reminders?',
      priority: 'HIGH',
      reason: 'Required before implementing background jobs.',
    },
    {
      id: 'Q-2',
      question: 'Who owns production hosting?',
      priority: 'MEDIUM',
      reason: 'Needed for deployment ownership.',
    },
  ],
  draftBrief: {
    title: 'B2B Client Portal MVP',
    overview: 'Validated 1 confirmed requirement(s).',
    inScope: ['Role-based login for Admin and Client users'],
    outOfScope: ['Native mobile apps'],
    timeline: 'Launch by June 15',
    constraints: ['To be confirmed'],
    acceptanceCriteria: ['To be confirmed: Formal UAT sign-off rules'],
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

describe('BriefResultsView', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    vi.spyOn(briefsApi, 'generateQuestionnaire').mockResolvedValue({
      originalRequest: COMPLETE_RESPONSE.originalRequest,
      preservedEvidence: COMPLETE_RESPONSE.evidence,
      questionnaire: {
        id: 'QNR-DEFAULT',
        title: 'Interactive Clarification Questionnaire',
        questions: [],
      },
    });
  });

  it('guides users across all seven workflow steps with progress indicator, collapsible original text, and inline View Source controls', async () => {
    const user = userEvent.setup();
    render(<BriefResultsView analysis={COMPLETE_RESPONSE} />);

    expect(
      screen.getByRole('region', { name: 'Brief Analysis Results' }),
    ).toBeInTheDocument();

    // No legacy Original & Evidence tab or four-tab rolelist
    expect(screen.queryByRole('tablist')).not.toBeInTheDocument();
    expect(
      screen.queryByText(/Original & Evidence/i),
    ).not.toBeInTheDocument();

    // Collapsible Original Request starts collapsed
    const toggleOriginalBtn = screen.getByRole('button', {
      name: 'Show Original Request',
    });
    expect(toggleOriginalBtn).toHaveAttribute('aria-expanded', 'false');
    expect(
      screen.queryByLabelText('Original client request text'),
    ).not.toBeInTheDocument();

    await user.click(toggleOriginalBtn);
    expect(
      screen.getByRole('button', { name: 'Hide Original Request' }),
    ).toHaveAttribute('aria-expanded', 'true');
    expect(
      screen.getByLabelText('Original client request text'),
    ).toHaveTextContent(COMPLETE_RESPONSE.originalRequest);
    expect(screen.getByTitle('Verified evidence EV-1')).toHaveTextContent(
      'role-based login',
    );
    await user.click(
      screen.getByRole('button', { name: 'Hide Original Request' }),
    );
    expect(
      screen.queryByLabelText('Original client request text'),
    ).not.toBeInTheDocument();

    // Position starts at Step 1 while actual completion starts at 0 / 7
    const progressBar = screen.getByRole('progressbar', {
      name: 'Guided workflow progress',
    });
    expect(screen.getByText('Viewing Step 1 of 7')).toBeInTheDocument();
    expect(progressBar).toHaveAttribute('aria-valuenow', '0');
    expect(progressBar).toHaveAttribute('aria-valuemax', '7');
    expect(screen.getByText('0 / 7 Steps Completed')).toBeInTheDocument();
    expect(screen.getByText('0% Complete')).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { name: 'Step 1: Confirmed Requirements' }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { name: 'Confirmed Requirements' }),
    ).toBeInTheDocument();
    expect(
      screen.getByText('Role-based login for Admin and Client users'),
    ).toBeInTheDocument();

    // Inline View Source toggle on Step 1
    await user.click(
      screen.getByRole('button', {
        name: 'View Source for Role-based login for Admin and Client users',
      }),
    );
    expect(screen.getByText('EV-1')).toBeInTheDocument();
    expect(screen.getByText('Verified')).toBeInTheDocument();
    expect(screen.getByText('chars 31–47')).toBeInTheDocument();
    expect(screen.getByText('“role-based login”')).toBeInTheDocument();

    // Step 2: Gaps & Conflicts via Next Step button marks Step 1 complete
    await user.click(
      screen.getByRole('button', {
        name: /Next Step: Gaps & Conflicts/i,
      }),
    );
    expect(screen.getByText('Viewing Step 2 of 7')).toBeInTheDocument();
    expect(progressBar).toHaveAttribute('aria-valuenow', '1');
    expect(screen.getByText('1 / 7 Steps Completed')).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { name: 'Unclear Requirements' }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { name: 'Missing Decisions' }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { name: 'Contradictions & Scope Risks' }),
    ).toBeInTheDocument();
    expect(screen.getByText('No Conflicts')).toBeInTheDocument();
    expect(screen.getByText('Automated reminders schedule')).toBeInTheDocument();
    expect(screen.getByText('Formal UAT sign-off rules')).toBeInTheDocument();

    // Inline View Source on unclear requirement
    await user.click(
      screen.getByRole('button', {
        name: 'View Source for Automated reminders schedule',
      }),
    );
    expect(screen.getByText('“automated reminders”')).toBeInTheDocument();

    // Step 3: Interactive Questionnaire (jumping via tab preserves completion at 1 / 7)
    await user.click(
      screen.getByRole('button', { name: /3\. Interactive Questionnaire/i }),
    );
    expect(screen.getByText('Viewing Step 3 of 7')).toBeInTheDocument();
    expect(progressBar).toHaveAttribute('aria-valuenow', '1');
    expect(
      screen.getByRole('heading', { name: 'Clarification Questions' }),
    ).toBeInTheDocument();
    expect(screen.getByText('Legacy Text-Only')).toBeInTheDocument();
    expect(
      screen.queryByText('What schedule should trigger automated reminders?'),
    ).not.toBeInTheDocument();

    await user.click(
      screen.getByRole('button', { name: 'Show Legacy Questions' }),
    );
    expect(
      screen.getByText('What schedule should trigger automated reminders?'),
    ).toBeInTheDocument();
    expect(screen.getByText('High Priority')).toBeInTheDocument();
    expect(screen.getByText('Medium Priority')).toBeInTheDocument();

    // Step 4: Technology Selection
    await user.click(
      screen.getByRole('button', { name: /4\. Technology Selection/i }),
    );
    expect(screen.getByText('Viewing Step 4 of 7')).toBeInTheDocument();
    expect(screen.getByText('1 / 7 Steps Completed')).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { name: 'Advisory Technology Stack Guidance' }),
    ).toBeInTheDocument();

    // Step 5: Technology Explanations
    await user.click(
      screen.getByRole('button', { name: /5\. Technology Explanations/i }),
    );
    expect(screen.getByText('Viewing Step 5 of 7')).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { name: 'Technology Explanations & Trade-offs' }),
    ).toBeInTheDocument();

    // Step 6: Final Brief & Readiness (combines Draft Brief, Deliverables Checklist w/ inline source, and Readiness)
    await user.click(
      screen.getByRole('button', { name: /6\. Final Brief & Readiness/i }),
    );
    expect(screen.getByText('Viewing Step 6 of 7')).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { name: 'Draft Project Brief' }),
    ).toBeInTheDocument();
    expect(screen.getByText('B2B Client Portal MVP')).toBeInTheDocument();
    expect(screen.getByText('Launch by June 15')).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { name: 'Deliverables Checklist' }),
    ).toBeInTheDocument();
    expect(screen.getByText('Confirmed Deliverable')).toBeInTheDocument();
    await user.click(
      screen.getByRole('button', {
        name: 'View Source for Client portal authentication module',
      }),
    );
    expect(screen.getByText('chars 31–47')).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { name: 'Readiness Assessment' }),
    ).toBeInTheDocument();
    expect(screen.getByText('42% Readiness')).toBeInTheDocument();
    expect(screen.getByText('2 / 6 Ready')).toBeInTheDocument();
    expect(
      screen.getByRole('img', { name: /Readiness breakdown/i }),
    ).toBeInTheDocument();

    // Step 7: Development Prompts (without duplicating Step 6 Draft Brief)
    await user.click(
      screen.getByRole('button', { name: /7\. Development Prompts/i }),
    );
    expect(screen.getByText('Viewing Step 7 of 7')).toBeInTheDocument();
    expect(screen.getByText('1 / 7 Steps Completed')).toBeInTheDocument();
    expect(progressBar).toHaveAttribute('aria-valuenow', '1');
    expect(
      screen.queryByRole('heading', { name: 'Draft Project Brief' }),
    ).not.toBeInTheDocument();
    expect(
      screen.getByRole('heading', {
        name: 'Final Project Blueprint & AI Coding Prompts',
      }),
    ).toBeInTheDocument();
    expect(
      screen.getByText('Draft Preview — Blockers Remain'),
    ).toBeInTheDocument();
    expect(screen.queryByText('Final Step Ready')).not.toBeInTheDocument();
  });

  it('supports editing draft brief, editing checklist with user-added badge, copying outputs across steps, and reset', async () => {
    const user = userEvent.setup();
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, 'clipboard', {
      value: { writeText },
      configurable: true,
    });
    const onReset = vi.fn();

    render(
      <BriefResultsView analysis={COMPLETE_RESPONSE} onResetAnalysis={onReset} />,
    );

    // Go to Step 6: Final Brief & Readiness and edit brief title + In Scope + Deliverables Checklist
    await user.click(
      screen.getByRole('button', { name: /6\. Final Brief & Readiness/i }),
    );
    await user.click(screen.getByRole('button', { name: 'Edit Brief' }));
    const titleInput = screen.getByLabelText('Brief Title');
    await user.clear(titleInput);
    await user.type(titleInput, 'Edited Enterprise Portal');

    const addInScopeInput = screen.getByLabelText('Add In Scope');
    await user.type(addInScopeInput, 'SSO Integration');
    await user.click(screen.getAllByRole('button', { name: 'Add' })[0]);
    await user.click(screen.getByRole('button', { name: 'Done Editing' }));

    expect(screen.getByText('Edited Enterprise Portal')).toBeInTheDocument();
    expect(screen.getByText('Human Edited')).toBeInTheDocument();
    expect(screen.getByText('• SSO Integration')).toBeInTheDocument();
    expect(screen.getByText('User Added')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Copy Brief' }));
    await waitFor(() => {
      expect(
        screen.getByRole('button', { name: 'Copied Brief' }),
      ).toBeInTheDocument();
    });
    expect(writeText).toHaveBeenLastCalledWith(
      expect.stringContaining('# Edited Enterprise Portal'),
    );

    // Deliverables Checklist editing and copying on Step 6
    await user.click(
      screen.getByLabelText('Confirm deliverable: Reminder workflow'),
    );
    expect(screen.getByText('2 / 2 Confirmed')).toBeInTheDocument();

    await user.type(
      screen.getByLabelText('New deliverable description'),
      'Security review checklist',
    );
    await user.click(screen.getByRole('button', { name: 'Add Deliverable' }));

    expect(screen.getByText('Security review checklist')).toBeInTheDocument();
    expect(screen.getByText('3 / 3 Confirmed')).toBeInTheDocument();
    expect(screen.getAllByText('User Added').length).toBeGreaterThanOrEqual(1);

    await user.click(screen.getByRole('button', { name: 'Copy Checklist' }));
    await waitFor(() => {
      expect(
        screen.getByRole('button', { name: 'Copied Checklist' }),
      ).toBeInTheDocument();
    });
    expect(writeText).toHaveBeenLastCalledWith(
      expect.stringContaining('- [x] Security review checklist [User Added]'),
    );

    // Step 3: Interactive Questionnaire (Copy Questions)
    await user.click(
      screen.getByRole('button', { name: /3\. Interactive Questionnaire/i }),
    );
    await user.click(screen.getByRole('button', { name: 'Copy Questions' }));
    await waitFor(() => {
      expect(
        screen.getByRole('button', { name: 'Copied Questions' }),
      ).toBeInTheDocument();
    });
    expect(writeText).toHaveBeenLastCalledWith(
      expect.stringContaining(
        '[HIGH] What schedule should trigger automated reminders?',
      ),
    );

    // Reset analysis callback
    await user.click(screen.getByRole('button', { name: 'Reset Analysis' }));
    expect(onReset).toHaveBeenCalledTimes(1);
  });

  it('supports inline deliverable editing/removal, resets stale copy labels on edits, and handles clipboard errors', async () => {
    const user = userEvent.setup();
    const writeText = vi
      .fn()
      .mockResolvedValueOnce(undefined)
      .mockRejectedValueOnce(new Error('Clipboard blocked'));
    Object.defineProperty(navigator, 'clipboard', {
      value: { writeText },
      configurable: true,
    });

    render(<BriefResultsView analysis={COMPLETE_RESPONSE} />);

    // Step 6: Copy brief, edit overview, and edit/remove deliverables on the same consolidated step
    await user.click(
      screen.getByRole('button', { name: /6\. Final Brief & Readiness/i }),
    );
    await user.click(screen.getByRole('button', { name: 'Copy Brief' }));
    await waitFor(() => {
      expect(
        screen.getByRole('button', { name: 'Copied Brief' }),
      ).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: 'Edit Brief' }));
    const overviewInput = screen.getByLabelText('Brief Overview');
    await user.clear(overviewInput);
    await user.type(overviewInput, 'Updated human overview.');
    await user.click(screen.getByRole('button', { name: 'Done Editing' }));

    expect(screen.getByText('Updated human overview.')).toBeInTheDocument();
    expect(
      screen.getByRole('button', { name: 'Copy Brief' }),
    ).toBeInTheDocument();

    // Edit existing deliverable inline and remove another on Step 6
    await user.click(
      screen.getByRole('button', { name: 'Edit deliverable DEL-1' }),
    );
    const delEditInput = screen.getByLabelText('Edit description for DEL-1');
    await user.clear(delEditInput);
    await user.type(delEditInput, 'Role-based auth & MFA module');
    await user.click(screen.getByRole('button', { name: 'Save' }));
    expect(
      screen.getByText('Role-based auth & MFA module'),
    ).toBeInTheDocument();

    await user.click(
      screen.getByRole('button', { name: 'Remove deliverable DEL-2' }),
    );
    expect(screen.queryByText('Reminder workflow')).not.toBeInTheDocument();

    // Clipboard error shows Copy Failed
    await user.click(screen.getByRole('button', { name: 'Copy Checklist' }));
    await waitFor(() => {
      expect(
        screen.getByRole('button', { name: 'Copy Failed' }),
      ).toBeInTheDocument();
    });
  });

  it('renders contradictions with inline View Source controls and all six readiness reasons', async () => {
    const user = userEvent.setup();
    const responseWithConflictsAndReasons: BriefAnalysisResponse = {
      ...COMPLETE_RESPONSE,
      originalRequest:
        'Launch by June 15. Delay public launch until October 1. Build a portal.',
      contradictions: [
        {
          id: 'CON-1',
          description: 'Conflicting delivery deadline statements in the request.',
          conflictingStatements: [
            'Launch by June 15',
            'Delay public launch until October 1',
          ],
          impact: 'Schedule cannot be locked until client confirms target date.',
        },
      ],
      readinessAssessment: {
        scope: 'NEEDS_CLARIFICATION',
        deliverables: 'READY',
        timeline: 'NEEDS_CLARIFICATION',
        responsibilities: 'MISSING',
        constraints: 'MISSING',
        acceptanceCriteria: 'MISSING',
        reasons: {
          scope: 'Scope needs clarification on automated reminder triggers.',
          deliverables: 'Deliverables are ready with 1 confirmed deliverable.',
          timeline: 'Timeline needs clarification due to conflicting launch dates.',
          responsibilities: 'Responsibilities are missing: deployment owner unspecified.',
          constraints: 'Constraints are missing from the client request.',
          acceptanceCriteria: 'Acceptance Criteria are missing: UAT rules absent.',
        },
      },
    };

    render(<BriefResultsView analysis={responseWithConflictsAndReasons} />);

    // Step 2: Gaps & Conflicts with both conflicting statements and inline source lookup
    await user.click(
      screen.getByRole('button', { name: /2\. Gaps & Conflicts/i }),
    );
    expect(
      screen.getByRole('heading', { name: 'Contradictions & Scope Risks' }),
    ).toBeInTheDocument();
    expect(screen.getByText('1 Conflict')).toBeInTheDocument();
    expect(screen.getByText('Conflict Detected')).toBeInTheDocument();
    expect(
      screen.getByText('Conflicting delivery deadline statements in the request.'),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        'Impact: Schedule cannot be locked until client confirms target date.',
      ),
    ).toBeInTheDocument();
    expect(screen.getByText('Statement 1')).toBeInTheDocument();
    expect(screen.getByText('Statement 2')).toBeInTheDocument();
    expect(screen.getByText('“Launch by June 15”')).toBeInTheDocument();
    expect(
      screen.getByText('“Delay public launch until October 1”'),
    ).toBeInTheDocument();

    await user.click(
      screen.getByRole('button', { name: 'View Source for CON-1 Statement 1' }),
    );
    expect(screen.getByText('Matched in Request')).toBeInTheDocument();
    expect(screen.getByText('chars 0–17')).toBeInTheDocument();

    // Step 6: Final Brief & Readiness showing all six dimension reasons
    await user.click(
      screen.getByRole('button', { name: /6\. Final Brief & Readiness/i }),
    );
    expect(
      screen.getByText('Scope needs clarification on automated reminder triggers.'),
    ).toBeInTheDocument();
    expect(
      screen.getByText('Deliverables are ready with 1 confirmed deliverable.'),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        'Timeline needs clarification due to conflicting launch dates.',
      ),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        'Responsibilities are missing: deployment owner unspecified.',
      ),
    ).toBeInTheDocument();
    expect(
      screen.getByText('Constraints are missing from the client request.'),
    ).toBeInTheDocument();
    expect(
      screen.getByText('Acceptance Criteria are missing: UAT rules absent.'),
    ).toBeInTheDocument();
  });

  it('auto-launches MCQs directly in Step 4, preserves Copy Questions while collapsed, and generates follow-ups from selected answers', async () => {
    const user = userEvent.setup();
    vi.spyOn(briefsApi, 'generateQuestionnaire')
      .mockResolvedValueOnce({
        originalRequest: COMPLETE_RESPONSE.originalRequest,
        preservedEvidence: COMPLETE_RESPONSE.evidence,
        questionnaire: {
          id: 'QNR-STEP4',
          title: 'Interactive Scope Clarifier',
          questions: [
            {
              id: 'Q-INT-1',
              question: 'How often should automated reminders run?',
              reason: 'Required to schedule background jobs.',
              priority: 'HIGH',
              dimension: 'scope',
              inputType: 'SINGLE_CHOICE',
              options: [
                {
                  id: 'OPT-DAILY',
                  label: 'Daily digest',
                  description: 'Sent once every morning.',
                },
                {
                  id: 'OPT-WEEKLY',
                  label: 'Weekly summary',
                  description: 'Sent once every Monday.',
                },
              ],
              relatedRequirementIds: ['REQ-2'],
              allowCustomAnswer: true,
              allowNotSure: true,
              allowSkip: true,
              placeholder: 'Or describe custom trigger...',
              unit: null,
            },
          ],
        },
      })
      .mockResolvedValueOnce({
        originalRequest: COMPLETE_RESPONSE.originalRequest,
        preservedEvidence: COMPLETE_RESPONSE.evidence,
        questionnaire: {
          id: 'QNR-STEP4-FOLLOWUP',
          title: 'Interactive Scope Clarifier',
          questions: [
            {
              id: 'Q-FOLLOW-1',
              question: 'Which delivery channels should receive the daily digest?',
              reason: 'Generated follow-up based on your daily digest choice.',
              priority: 'MEDIUM',
              dimension: 'deliverables',
              inputType: 'MULTIPLE_CHOICE',
              options: [
                {
                  id: 'OPT-EMAIL',
                  label: 'Email alerts',
                  description: 'Delivered to user inbox.',
                },
                {
                  id: 'OPT-INAPP',
                  label: 'In-app notifications',
                  description: 'Shown inside portal bell menu.',
                },
              ],
              relatedRequirementIds: ['CTX-FOLLOWUP'],
              allowCustomAnswer: true,
              allowNotSure: true,
              allowSkip: true,
              placeholder: null,
              unit: null,
            },
          ],
        },
      });
    vi.spyOn(briefsApi, 'validateQuestionnaireAnswers').mockResolvedValueOnce({
      valid: true,
      errors: [],
      originalClientConfirmed: COMPLETE_RESPONSE.confirmedRequirements,
      userProvidedDecisions: [
        {
          questionId: 'Q-FOLLOW-1',
          inputType: 'MULTIPLE_CHOICE',
          status: 'ANSWERED',
          provenance: 'USER_PROVIDED',
          resolvedSummary: 'Email alerts',
          relatedRequirementIds: ['CTX-FOLLOWUP'],
          requiresClientSignOff: true,
        },
      ],
      clientApprovedDecisions: [],
      aiRecommendations: [],
      unresolvedDecisions: [],
    });

    render(<BriefResultsView analysis={COMPLETE_RESPONSE} />);

    // Auto-loads interactive MCQs directly upon visiting Step 3 without extra button clicks
    await user.click(
      screen.getByRole('button', { name: /3\. Interactive Questionnaire/i }),
    );

    await waitFor(() => {
      expect(
        screen.getByRole('heading', { name: 'Interactive Scope Clarifier' }),
      ).toBeInTheDocument();
    });

    // MCQs & option explanations shown directly; legacy questions remain collapsed with Copy Questions intact
    expect(screen.getByText('Sent once every morning.')).toBeInTheDocument();
    expect(
      screen.getByRole('button', { name: 'Show Legacy Questions' }),
    ).toHaveAttribute('aria-expanded', 'false');
    expect(
      screen.getByRole('button', { name: 'Copy Questions' }),
    ).toBeInTheDocument();

    // Select an MCQ answer and generate relevant follow-up questions
    await user.click(screen.getByRole('radio', { name: /Daily digest/i }));
    await user.click(
      screen.getByRole('button', { name: 'Generate Follow-Ups' }),
    );

    await waitFor(() => {
      expect(
        screen.getByText(
          'Which delivery channels should receive the daily digest?',
        ),
      ).toBeInTheDocument();
    });

    expect(briefsApi.generateQuestionnaire).toHaveBeenNthCalledWith(
      2,
      expect.objectContaining({
        previousAnswers: [
          expect.objectContaining({
            questionId: 'Q-INT-1',
            status: 'ANSWERED',
            selectedOptionIds: ['OPT-DAILY'],
          }),
        ],
      }),
      expect.any(AbortSignal),
    );
    expect(screen.getByText('Delivered to user inbox.')).toBeInTheDocument();

    await user.click(screen.getByRole('checkbox', { name: /Email alerts/i }));
    await user.click(screen.getByRole('button', { name: 'Review & Verify' }));
    await user.click(screen.getByRole('button', { name: 'Verify Answers' }));

    await waitFor(() => {
      expect(screen.getByText('Answers Verified')).toBeInTheDocument();
    });
    expect(screen.getByText('User Provided: 1')).toBeInTheDocument();
  });

  it('supports keyboard step navigation, loading/error retry states, and clear next-step actions', async () => {
    const user = userEvent.setup();
    vi.spyOn(briefsApi, 'generateQuestionnaire')
      .mockRejectedValueOnce(new Error('Questionnaire service busy'))
      .mockResolvedValueOnce({
        originalRequest: COMPLETE_RESPONSE.originalRequest,
        preservedEvidence: COMPLETE_RESPONSE.evidence,
        questionnaire: {
          id: 'QNR-EMPTY',
          title: 'Project Clarification Questionnaire',
          questions: [],
        },
      });

    render(<BriefResultsView analysis={COMPLETE_RESPONSE} />);

    // Keyboard navigation from Step 1 via ArrowRight / End / Home / ArrowLeft
    const step1Btn = screen.getByRole('button', {
      name: /1\. Confirmed Requirements/i,
    });
    step1Btn.focus();
    await user.keyboard('{ArrowRight}');
    expect(
      screen.getByRole('heading', {
        name: 'Step 2: Gaps & Conflicts',
      }),
    ).toBeInTheDocument();

    await user.keyboard('{ArrowLeft}');
    expect(
      screen.getByRole('heading', { name: 'Step 1: Confirmed Requirements' }),
    ).toBeInTheDocument();

    await user.keyboard('{End}');
    expect(
      screen.getByRole('heading', {
        name: 'Step 7: Development Prompts',
      }),
    ).toBeInTheDocument();

    await user.keyboard('{Home}');
    expect(
      screen.getByRole('heading', { name: 'Step 1: Confirmed Requirements' }),
    ).toBeInTheDocument();

    // Error -> Retry -> Empty questionnaire state in Step 3 (auto-triggered on Step 3 open)
    await user.click(
      screen.getByRole('button', { name: /3\. Interactive Questionnaire/i }),
    );
    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(
        'Questionnaire service busy',
      );
    });

    await user.click(
      screen.getAllByRole('button', { name: 'Retry Questions' })[0],
    );
    await waitFor(() => {
      expect(
        screen.getByText(/No unclear or missing decisions require interactive clarification/i),
      ).toBeInTheDocument();
    });
  });

  it('never shows Final Step Ready while blockers remain and displays it only when critical blockers and required tech approvals are resolved', async () => {
    const user = userEvent.setup();
    const fullyResolvedAnalysis: BriefAnalysisResponse = {
      originalRequest:
        'Build a simple static portfolio site in 15 days with contact form.',
      confirmedRequirements: [
        {
          id: 'REQ-1',
          category: 'Project Type',
          description: 'Static portfolio site with contact form',
          classification: 'CONFIRMED',
          evidence: 'static portfolio site',
          explanation: 'Explicitly confirmed.',
        },
      ],
      unclearRequirements: [],
      missingDecisions: [],
      evidence: [],
      deliverables: [
        {
          id: 'DEL-1',
          description: 'Portfolio pages and contact form',
          source: 'portfolio site',
          confirmed: true,
          userAdded: false,
        },
      ],
      clarificationQuestions: [],
      draftBrief: {
        title: 'Portfolio Website',
        overview: 'Verified portfolio scope.',
        inScope: ['Static portfolio site with contact form'],
        outOfScope: [],
        timeline: '15 days',
        constraints: ['HTTPS deployment'],
        acceptanceCriteria: ['Contact form validation passes'],
      },
      contradictions: [],
      readinessAssessment: {
        scope: 'READY',
        deliverables: 'READY',
        timeline: 'READY',
        responsibilities: 'READY',
        constraints: 'READY',
        acceptanceCriteria: 'READY',
      },
    };

    vi.spyOn(briefsApi, 'generateTechGuidance').mockResolvedValue({
      advisoryDisclaimer: 'Advisory suggestions only.',
      architectureOverview: 'Simple static storefront architecture.',
      recommendations: [
        {
          category: 'FRONTEND',
          recommendedChoice: 'React + TypeScript + Vite',
          rationale: 'Fast UI build for a portfolio site.',
          alternatives: [],
          avoidedTechnologies: [],
          groundedBriefReferences: ['Static portfolio site'],
        },
      ],
      unnecessaryTechnologiesAvoided: [],
      unresolvedBriefBlockers: [],
      technologyExplanations: [],
      paymentGuidance: null,
    });

    render(<BriefResultsView analysis={fullyResolvedAnalysis} />);

    // Open Step 7 BEFORE approving stack -> must still show Draft Preview — Blockers Remain
    await user.click(
      screen.getByRole('button', { name: /7\. Development Prompts/i }),
    );
    expect(
      screen.getByText('Draft Preview — Blockers Remain'),
    ).toBeInTheDocument();
    expect(screen.queryByText('Final Step Ready')).not.toBeInTheDocument();

    // Go to Step 4, generate guidance, and explicitly approve the Frontend technology selection
    await user.click(
      screen.getByRole('button', { name: /4\. Technology Selection/i }),
    );
    await user.click(
      screen.getByRole('button', { name: 'Get Tech Guidance' }),
    );
    const approveCheckbox = await screen.findByLabelText(
      'Approve Frontend selection',
    );
    await user.click(approveCheckbox);

    // Return to Step 7 -> with zero critical blockers and all stack layers approved, Final Step Ready appears
    await user.click(
      screen.getByRole('button', { name: /7\. Development Prompts/i }),
    );
    expect(screen.getByText('Final Step Ready')).toBeInTheDocument();
    expect(
      screen.queryByText('Draft Preview — Blockers Remain'),
    ).not.toBeInTheDocument();
  });

  it('preserves questionnaire answers across step navigation and invalidates affected downstream steps on answer or deliverable edits', async () => {
    const user = userEvent.setup();
    vi.spyOn(briefsApi, 'generateQuestionnaire').mockResolvedValue({
      originalRequest: COMPLETE_RESPONSE.originalRequest,
      preservedEvidence: COMPLETE_RESPONSE.evidence,
      questionnaire: {
        id: 'QNR-NAV-1',
        title: 'Navigation Persistence Questionnaire',
        questions: [
          {
            id: 'Q-AUTH',
            question: 'Which reminder cadence should be supported?',
            reason: 'Clarifies automated reminder schedule.',
            priority: 'HIGH',
            dimension: 'scope',
            inputType: 'SINGLE_CHOICE',
            options: [
              {
                id: 'OPT-DAILY',
                label: 'Daily digest reminders',
                description: 'Send one daily summary email.',
              },
              {
                id: 'OPT-WEEKLY',
                label: 'Weekly digest reminders',
                description: 'Send one weekly reminder email.',
              },
            ],
            relatedRequirementIds: ['REQ-2'],
            allowCustomAnswer: false,
            allowNotSure: false,
            allowSkip: false,
            placeholder: null,
            unit: null,
          },
          {
            id: 'Q-OWNER',
            question: 'Who owns production hosting?',
            reason: 'Defines infrastructure ownership.',
            priority: 'MEDIUM',
            dimension: 'responsibilities',
            inputType: 'TEXT',
            options: [],
            relatedRequirementIds: ['REQ-3'],
            allowCustomAnswer: false,
            allowNotSure: true,
            allowSkip: true,
            placeholder: 'e.g. Client DevOps team',
            unit: null,
          },
        ],
      },
    });
    vi.spyOn(briefsApi, 'validateQuestionnaireAnswers').mockResolvedValue({
      valid: true,
      errors: [],
      originalClientConfirmed: COMPLETE_RESPONSE.confirmedRequirements,
      userProvidedDecisions: [],
      clientApprovedDecisions: [
        {
          questionId: 'Q-AUTH',
          inputType: 'SINGLE_CHOICE',
          status: 'ANSWERED',
          provenance: 'CLIENT_APPROVED',
          resolvedSummary: 'Daily digest reminders',
          relatedRequirementIds: ['REQ-2'],
          requiresClientSignOff: false,
        },
      ],
      aiRecommendations: [],
      unresolvedDecisions: [],
    });
    vi.spyOn(briefsApi, 'refineBrief').mockResolvedValue({
      refinedBriefAnalysis: {
        ...COMPLETE_RESPONSE,
        unclearRequirements: [],
        missingDecisions: [],
        deliverables: COMPLETE_RESPONSE.deliverables.map((d) => ({
          ...d,
          confirmed: true,
        })),
        clarificationQuestions: [],
        readinessAssessment: {
          scope: 'READY',
          deliverables: 'READY',
          timeline: 'READY',
          responsibilities: 'READY',
          constraints: 'READY',
          acceptanceCriteria: 'READY',
        },
      },
      validationSummary: {
        valid: true,
        errors: [],
        originalClientConfirmed: COMPLETE_RESPONSE.confirmedRequirements,
        userProvidedDecisions: [],
        clientApprovedDecisions: [],
        aiRecommendations: [],
        unresolvedDecisions: [],
      },
      resolvedQuestionIds: ['Q-AUTH'],
      keptUnresolvedQuestionIds: ['Q-OWNER'],
      readinessBefore: COMPLETE_RESPONSE.readinessAssessment,
      readinessAfter: {
        scope: 'READY',
        deliverables: 'READY',
        timeline: 'READY',
        responsibilities: 'READY',
        constraints: 'READY',
        acceptanceCriteria: 'READY',
      },
      readinessScoreBefore: {
        readyCount: 2,
        needsClarificationCount: 1,
        missingCount: 3,
        totalDimensions: 6,
        scorePercent: 42,
        scoringFormula: 'test',
        dimensionStatuses: { scope: 'NEEDS_CLARIFICATION' },
      },
      readinessScoreAfter: {
        readyCount: 6,
        needsClarificationCount: 0,
        missingCount: 0,
        totalDimensions: 6,
        scorePercent: 100,
        scoringFormula: 'test',
        dimensionStatuses: { scope: 'READY' },
      },
    });
    vi.spyOn(briefsApi, 'generateTechGuidance').mockResolvedValue({
      advisoryDisclaimer: 'Advisory only.',
      architectureOverview: 'Modular React + Spring Boot stack.',
      recommendations: [
        {
          category: 'FRONTEND',
          recommendedChoice: 'React + TypeScript + Vite',
          rationale: 'Accessible UI stack.',
          alternatives: [],
          avoidedTechnologies: [],
          groundedBriefReferences: ['REQ-1'],
        },
      ],
      unnecessaryTechnologiesAvoided: [],
      unresolvedBriefBlockers: [],
      technologyExplanations: [],
      paymentGuidance: null,
    });
    vi.spyOn(briefsApi, 'generateBlueprint').mockResolvedValue({
      projectTitle: 'B2B Client Portal MVP',
      blueprintSummary: 'Verified blueprint.',
      architecture: {
        style: 'Modular Monolith',
        rationale: 'Single deployment unit.',
        layerTechnologies: { FRONTEND: 'React + TypeScript + Vite' },
        approvedTechnicalDecisions: [],
        unapprovedTechnicalSelections: [],
        outOfScopeGuardrails: [],
      },
      modules: [],
      workflows: [],
      dataRequirements: {
        storageMode: 'Stateless',
        confirmedDataEntities: [],
        stateAndRetentionNotes: [],
        unresolvedDataDecisions: [],
      },
      security: {
        selectedSecurityApproach: 'HTTPS',
        baselineControls: [],
        unresolvedSecurityDecisions: [],
      },
      testing: {
        selectedTestingApproach: 'Vitest',
        testPlans: [],
        acceptanceChecks: [],
      },
      unresolvedDecisions: [],
      provenanceBoundaryNote: 'Never invent requirements.',
    });
    vi.spyOn(briefsApi, 'generateCustomizedPrompts').mockResolvedValue({
      deliveryMode: 'MASTER',
      toolProfile: {
        tool: 'ANTIGRAVITY',
        displayName: 'Google Antigravity',
        deliveryMode: 'MASTER',
        executionGuidance: ['Verify tests'],
        doNotAssumeCapabilities: ['No creds'],
      },
      masterPrompt: {
        title: 'Master Build Prompt',
        targetAiTool: 'ANTIGRAVITY',
        targetMode: 'MASTER',
        promptMarkdown: '# Build MVP cleanly',
        includedConfirmedFeatures: ['Role-based login'],
        excludedUnapprovedItems: [],
        labeledUnresolvedDecisions: [],
        activeGuardrails: [],
        readinessWarning: null,
        promptReadinessStatus: 'DEVELOPMENT_READY',
        draftPreview: false,
        criticalBlockers: [],
        pendingStackApprovals: [],
      },
      phaseWisePrompts: null,
    });

    render(<BriefResultsView analysis={COMPLETE_RESPONSE} />);

    // Open Step 3, select Daily digest, advance to Q2, type text, then navigate to Step 6 and back to Step 3
    await user.click(
      screen.getByRole('button', { name: /3\. Interactive Questionnaire/i }),
    );
    await waitFor(() => {
      expect(
        screen.getByText('Navigation Persistence Questionnaire'),
      ).toBeInTheDocument();
    });
    await user.click(
      screen.getByRole('radio', { name: /Daily digest reminders/i }),
    );
    await user.click(screen.getByRole('button', { name: 'Next' }));
    expect(screen.getByText('Question 2 of 2')).toBeInTheDocument();
    await user.type(
      screen.getByLabelText('Your text answer'),
      'Client DevOps owns hosting',
    );

    // Leave Step 3 -> Step 6 -> return to Step 3: position & answers must both be preserved
    await user.click(
      screen.getByRole('button', { name: /6\. Final Brief & Readiness/i }),
    );
    expect(
      screen.getByRole('heading', { name: 'Deliverables Checklist' }),
    ).toBeInTheDocument();
    await user.click(
      screen.getByRole('button', { name: /3\. Interactive Questionnaire/i }),
    );
    expect(screen.getByText('Question 2 of 2')).toBeInTheDocument();
    expect(screen.getByLabelText('Your text answer')).toHaveValue(
      'Client DevOps owns hosting',
    );
    await user.click(screen.getByRole('button', { name: 'Previous' }));
    expect(
      screen.getByRole('radio', { name: /Daily digest reminders/i }),
    ).toBeChecked();

    // Complete Step 3 (Verify + Apply), Step 4 (Tech Selection + Approve), Step 5 (Mark Complete), Step 6 (Mark Complete), Step 7 (Generate Blueprint & Prompts)
    await user.click(screen.getByRole('button', { name: 'Next' }));
    await user.click(screen.getByRole('button', { name: 'Review & Verify' }));
    await user.click(screen.getByRole('button', { name: 'Verify Answers' }));
    await waitFor(() => {
      expect(screen.getByText('Answers Verified')).toBeInTheDocument();
    });
    await user.click(
      screen.getByRole('button', { name: 'Apply Verified Answers to Brief' }),
    );
    await waitFor(() => {
      expect(screen.getByText('1 / 7 Steps Completed')).toBeInTheDocument();
    });

    await user.click(
      screen.getByRole('button', { name: /4\. Technology Selection/i }),
    );
    await user.click(
      screen.getByRole('button', { name: 'Get Tech Guidance' }),
    );
    await user.click(
      await screen.findByLabelText('Approve Frontend selection'),
    );
    expect(screen.getByText('2 / 7 Steps Completed')).toBeInTheDocument();

    // Verify Step 4 selection keeps cards compact (no full explanation prose) and Step 5 shows full explanations without radio controls
    expect(
      screen.queryByRole('heading', { name: 'Technology Explanations & Trade-offs' }),
    ).not.toBeInTheDocument();
    await user.click(
      screen.getByRole('button', { name: /5\. Technology Explanations/i }),
    );
    expect(
      screen.getByRole('heading', { name: 'Technology Explanations & Trade-offs' }),
    ).toBeInTheDocument();
    expect(
      screen.queryByLabelText('Approve Frontend selection'),
    ).not.toBeInTheDocument();
    await user.click(
      screen.getByRole('button', { name: 'Mark Step 5 Complete' }),
    );

    await user.click(
      screen.getByRole('button', { name: /6\. Final Brief & Readiness/i }),
    );
    await user.click(
      screen.getByRole('button', { name: 'Mark Step 6 Complete' }),
    );
    expect(screen.getByText('4 / 7 Steps Completed')).toBeInTheDocument();

    await user.click(
      screen.getByRole('button', { name: /7\. Development Prompts/i }),
    );
    await user.click(
      screen.getByRole('button', { name: 'Generate Blueprint & Prompts' }),
    );
    await waitFor(() => {
      expect(screen.getByText('5 / 7 Steps Completed')).toBeInTheDocument();
    });
    // Step 7 does NOT duplicate Step 6 Read-Only Refined Brief / Deliverables / Readiness Summary cards
    expect(
      screen.queryByRole('heading', { name: 'Readiness Summary' }),
    ).not.toBeInTheDocument();

    // Now go back to Step 3 and change Q1 answer -> Step 3 & downstream Steps 4, 5, 6, 7 must invalidate!
    await user.click(
      screen.getByRole('button', { name: /3\. Interactive Questionnaire/i }),
    );
    await user.click(
      screen.getByRole('button', {
        name: /Jump to question 1: Which reminder cadence/i,
      }),
    );
    await user.click(
      screen.getByRole('radio', { name: /Weekly digest reminders/i }),
    );

    expect(screen.getByText('0 / 7 Steps Completed')).toBeInTheDocument();
    expect(screen.getByText(/Update Notice:/i)).toBeInTheDocument();
    expect(screen.getAllByText('Needs Review').length).toBeGreaterThanOrEqual(4);
  });

  it('displays Responsibilities, Design & Performance, and linked Open Decisions that jump to the matching interactive question', async () => {
    const user = userEvent.setup();
    vi.spyOn(briefsApi, 'generateQuestionnaire').mockResolvedValue({
      originalRequest: 'Build a modern e-commerce store in 15 days.',
      preservedEvidence: [],
      questionnaire: {
        id: 'QNR-DEC',
        title: 'Storefront Clarification',
        questions: [
          {
            id: 'Q-1',
            question: 'What visual direction fits your "modern" request?',
            reason: 'Visual style.',
            priority: 'MEDIUM',
            dimension: 'design',
            inputType: 'SINGLE_CHOICE',
            options: [
              { id: 'OPT-MIN', label: 'Clean minimal', description: 'Crisp layout.' },
            ],
            relatedRequirementIds: ['REQ-MOD'],
            allowCustomAnswer: true,
            allowNotSure: true,
            allowSkip: true,
          },
          {
            id: 'Q-2',
            question: 'Which payment gateway or checkout provider should we support?',
            reason: 'Required for checkout.',
            priority: 'HIGH',
            dimension: 'scope',
            inputType: 'MULTIPLE_CHOICE',
            options: [
              { id: 'OPT-STRIPE', label: 'Stripe', description: 'Global cards.' },
            ],
            relatedRequirementIds: ['CTX-PAYMENT-METHODS'],
            allowCustomAnswer: true,
            allowNotSure: true,
            allowSkip: true,
          },
        ],
      },
    });

    const structuredAnalysis: BriefAnalysisResponse = {
      ...COMPLETE_RESPONSE,
      draftBrief: {
        title: 'Modern Storefront MVP',
        overview: 'E-commerce website. Validated 2 confirmed requirement(s); 1 missing decision(s) remain to be confirmed.',
        inScope: ['E-commerce website'],
        outOfScope: ['Native mobile apps'],
        timeline: '15-day duration',
        constraints: ['To be confirmed'],
        acceptanceCriteria: ['To be confirmed'],
        responsibilities: ['Client will supply product copy'],
        designAndPerformance: ['To be confirmed (Design:) Visual style for "modern"'],
        openDecisions: [
          {
            id: 'DEC-PAY-PROVIDER',
            description: 'Payment gateway / checkout provider selection',
            category: 'Payments',
            classification: 'MISSING',
            priority: 'HIGH',
            linkedQuestionId: 'Q-2',
            linkedQuestionPrompt: 'Which payment gateway or checkout provider should we support?',
            interactiveTopicKey: 'payment_methods',
          },
        ],
      },
    };

    render(<BriefResultsView analysis={structuredAnalysis} />);

    await user.click(
      screen.getByRole('button', { name: /6\. Final Brief & Readiness/i }),
    );

    expect(
      screen.getByRole('heading', { name: 'Responsibilities' }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(/Client will supply product copy/i),
    ).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { name: 'Design & Performance' }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(/Visual style for "modern"/i),
    ).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { name: /Open Decisions \(1\)/i }),
    ).toBeInTheDocument();

    await user.click(
      screen.getByRole('button', { name: 'Answer in Questionnaire' }),
    );

    await waitFor(() => {
      expect(
        screen.getByRole('heading', {
          name: 'Which payment gateway or checkout provider should we support?',
        }),
      ).toBeInTheDocument();
    });
  });
});
