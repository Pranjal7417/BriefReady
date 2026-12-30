import type {
  ClarificationQuestion,
  Deliverable,
  DraftBrief,
} from '../api/types';

function formatListBlock(items: string[], fallback: string): string {
  if (items.length === 0) {
    return `- ${fallback}`;
  }
  return items.map((item) => `- ${item}`).join('\n');
}

export function formatBriefForCopy(brief: DraftBrief): string {
  const sections = [
    `# ${brief.title}`,
    '',
    '## Overview',
    brief.overview,
    '',
    '## In Scope',
    formatListBlock(brief.inScope, 'No confirmed in-scope items yet.'),
    '',
    '## Out of Scope',
    formatListBlock(brief.outOfScope, 'No explicit exclusions specified.'),
    '',
    '## Timeline',
    brief.timeline?.trim() || 'To be confirmed',
    '',
    '## Constraints',
    formatListBlock(brief.constraints, 'To be confirmed'),
    '',
    '## Acceptance Criteria',
    formatListBlock(brief.acceptanceCriteria, 'To be confirmed'),
  ];

  if (brief.responsibilities && brief.responsibilities.length > 0) {
    sections.push(
      '',
      '## Responsibilities',
      formatListBlock(brief.responsibilities, 'To be confirmed'),
    );
  }

  if (brief.designAndPerformance && brief.designAndPerformance.length > 0) {
    sections.push(
      '',
      '## Design & Performance',
      formatListBlock(brief.designAndPerformance, 'To be confirmed'),
    );
  }

  if (brief.openDecisions && brief.openDecisions.length > 0) {
    sections.push(
      '',
      '## Open Decisions',
      ...brief.openDecisions.map(
        (decision) =>
          `- [${decision.priority} | ${decision.category}] ${decision.description}${
            decision.linkedQuestionId
              ? ` (Linked Question ${decision.linkedQuestionId}: ${decision.linkedQuestionPrompt ?? ''})`
              : ''
          }`,
      ),
    );
  }

  return sections.join('\n');
}

export function formatChecklistForCopy(deliverables: Deliverable[]): string {
  if (deliverables.length === 0) {
    return 'No deliverables in checklist.';
  }

  return deliverables
    .map((item) => {
      const box = item.confirmed ? '[x]' : '[ ]';
      const userTag = item.userAdded ? ' [User Added]' : '';
      return `- ${box} ${item.description}${userTag}`;
    })
    .join('\n');
}

export function formatQuestionsForCopy(
  questions: ClarificationQuestion[],
): string {
  if (questions.length === 0) {
    return 'No clarification questions required.';
  }

  return questions
    .map(
      (q, index) =>
        `${index + 1}. [${q.priority}] ${q.question}\n   Reason: ${q.reason}`,
    )
    .join('\n');
}

export async function copyTextToClipboard(text: string): Promise<void> {
  if (
    typeof navigator === 'undefined' ||
    !navigator.clipboard ||
    typeof navigator.clipboard.writeText !== 'function'
  ) {
    throw new Error('Clipboard API is unavailable in this browser.');
  }
  await navigator.clipboard.writeText(text);
}
