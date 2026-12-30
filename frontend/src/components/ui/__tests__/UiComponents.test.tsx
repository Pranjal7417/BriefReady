import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Badge, Button, Card, Textarea } from '../index';

describe('Reusable UI components', () => {
  it('renders Button variants and handles loading/click states', async () => {
    const user = userEvent.setup();
    const onClick = vi.fn();

    const { rerender } = render(
      <Button variant="primary" onClick={onClick}>
        Submit
      </Button>,
    );

    const btn = screen.getByRole('button', { name: 'Submit' });
    await user.click(btn);
    expect(onClick).toHaveBeenCalledTimes(1);

    rerender(
      <Button variant="secondary" isLoading loadingText="Checking...">
        Submit
      </Button>,
    );

    const loadingBtn = screen.getByRole('button', { name: 'Checking...' });
    expect(loadingBtn).toBeDisabled();
    expect(loadingBtn).toHaveAttribute('aria-busy', 'true');
  });

  it('renders Badge variants with accessible text labels alongside semantic colors', () => {
    render(
      <div>
        <Badge variant="confirmed" />
        <Badge variant="unclear" />
        <Badge variant="missing" />
      </div>,
    );

    expect(screen.getByText('Confirmed')).toBeInTheDocument();
    expect(screen.getByText('Unclear')).toBeInTheDocument();
    expect(screen.getByText('Missing')).toBeInTheDocument();
  });

  it('renders Card title, subtitle, and content', () => {
    render(
      <Card title="Brief Summary" subtitle="Grounded output">
        <p>Card body content</p>
      </Card>,
    );

    expect(screen.getByRole('heading', { name: 'Brief Summary' })).toBeInTheDocument();
    expect(screen.getByText('Grounded output')).toBeInTheDocument();
    expect(screen.getByText('Card body content')).toBeInTheDocument();
  });

  it('renders Textarea with accessible label, helper text, and error alert', () => {
    render(
      <Textarea
        label="Client Notes"
        value="Initial scope"
        onChange={() => {}}
        helperText="Paste raw text"
        error="Input is too short"
        showCount
      />,
    );

    const textarea = screen.getByLabelText('Client Notes');
    expect(textarea).toHaveAttribute('aria-invalid', 'true');
    expect(screen.getByText('Paste raw text')).toBeInTheDocument();
    expect(screen.getByRole('alert')).toHaveTextContent('Input is too short');
    expect(screen.getByText('13 chars')).toBeInTheDocument();
  });
});
