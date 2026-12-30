import type { ClarificationQuestion, Deliverable, EvidenceItem } from '../../api/types';
import { ClarificationQuestionsPanel } from './ClarificationQuestionsPanel';
import { DeliverablesChecklistPanel } from './DeliverablesChecklistPanel';

interface DeliverablesAndQuestionsPanelProps {
  deliverables: Deliverable[];
  clarificationQuestions: ClarificationQuestion[];
  originalRequest?: string;
  evidence?: EvidenceItem[];
  onToggleDeliverable: (id: string) => void;
  onUpdateDeliverable: (id: string, description: string) => void;
  onAddDeliverable: (description: string) => void;
  onRemoveDeliverable: (id: string) => void;
  onCopyChecklist: () => void;
  checklistCopyState: 'idle' | 'copied' | 'error';
  onCopyQuestions: () => void;
  questionsCopyState: 'idle' | 'copied' | 'error';
}

export function DeliverablesAndQuestionsPanel({
  deliverables,
  clarificationQuestions,
  originalRequest,
  evidence = [],
  onToggleDeliverable,
  onUpdateDeliverable,
  onAddDeliverable,
  onRemoveDeliverable,
  onCopyChecklist,
  checklistCopyState,
  onCopyQuestions,
  questionsCopyState,
}: DeliverablesAndQuestionsPanelProps) {
  return (
    <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
      <div className="lg:col-span-6">
        <DeliverablesChecklistPanel
          deliverables={deliverables}
          originalRequest={originalRequest}
          evidence={evidence}
          onToggleDeliverable={onToggleDeliverable}
          onUpdateDeliverable={onUpdateDeliverable}
          onAddDeliverable={onAddDeliverable}
          onRemoveDeliverable={onRemoveDeliverable}
          onCopyChecklist={onCopyChecklist}
          checklistCopyState={checklistCopyState}
        />
      </div>

      <div className="lg:col-span-6">
        <ClarificationQuestionsPanel
          clarificationQuestions={clarificationQuestions}
          onCopyQuestions={onCopyQuestions}
          questionsCopyState={questionsCopyState}
        />
      </div>
    </div>
  );
}
