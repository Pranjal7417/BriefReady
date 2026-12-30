import {
  formatBriefForCopy,
  formatChecklistForCopy,
  formatQuestionsForCopy,
} from '../briefFormatters';

describe('briefFormatters', () => {
  it('formats edited draft brief into clean markdown', () => {
    const markdown = formatBriefForCopy({
      title: 'Client Portal MVP',
      overview: 'Portal for invoice tracking.',
      inScope: ['Role-based login'],
      outOfScope: ['Native iOS app'],
      timeline: '4 weeks',
      constraints: ['AWS hosting only'],
      acceptanceCriteria: ['UAT sign-off'],
      responsibilities: ['Client supplies brand assets'],
      designAndPerformance: ['Design: Match brand guidelines'],
      openDecisions: [
        {
          id: 'DEC-PAY-PROVIDER',
          description: 'Payment gateway / checkout provider selection',
          category: 'Payments',
          classification: 'MISSING',
          priority: 'HIGH',
          linkedQuestionId: 'Q-2',
          linkedQuestionPrompt: 'Which payment gateway should checkout support?',
          interactiveTopicKey: 'payment_methods',
        },
      ],
    });

    expect(markdown).toContain('# Client Portal MVP');
    expect(markdown).toContain('## Overview\nPortal for invoice tracking.');
    expect(markdown).toContain('- Role-based login');
    expect(markdown).toContain('## Timeline\n4 weeks');
    expect(markdown).toContain('- AWS hosting only');
    expect(markdown).toContain('- UAT sign-off');
    expect(markdown).toContain('## Responsibilities\n- Client supplies brand assets');
    expect(markdown).toContain('## Design & Performance\n- Design: Match brand guidelines');
    expect(markdown).toContain('## Open Decisions');
    expect(markdown).toContain('Linked Question Q-2');
  });

  it('formats checklist distinguishing confirmed and user-added items', () => {
    const text = formatChecklistForCopy([
      {
        id: 'DEL-1',
        description: 'Login module',
        source: 'role-based login',
        confirmed: true,
        userAdded: false,
      },
      {
        id: 'DEL-U1',
        description: 'Kickoff workshop deck',
        source: null,
        confirmed: false,
        userAdded: true,
      },
    ]);

    expect(text).toBe(
      '- [x] Login module\n- [ ] Kickoff workshop deck [User Added]',
    );
  });

  it('formats clarification questions with priority and reason', () => {
    const text = formatQuestionsForCopy([
      {
        id: 'Q-1',
        question: 'Which roles are needed?',
        priority: 'HIGH',
        reason: 'Missing role definitions.',
      },
    ]);

    expect(text).toBe(
      '1. [HIGH] Which roles are needed?\n   Reason: Missing role definitions.',
    );
  });
});
