// @vitest-environment jsdom

import '@testing-library/jest-dom/vitest';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import AssistantPanel from './AssistantPanel';

const routeResponse = {
  clarification: null,
  intent: {
    origin: 'Indiranagar',
    destination: 'MG Road',
    mode: 'distance',
    avoidHighways: true,
  },
  originCandidates: [
    { label: 'Indiranagar station', lat: 12.978, lng: 77.638 },
    { label: 'Another origin', lat: 12.979, lng: 77.639 },
  ],
  destinationCandidates: [
    { label: 'MG Road station', lat: 12.975, lng: 77.606 },
  ],
};

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe('AssistantPanel', () => {
  it('requires location selection and confirms reviewed options', async () => {
    const user = userEvent.setup();
    const onConfirm = vi.fn();

    const fetchMock = vi.fn().mockResolvedValue({
      ok: true,
      json: async () => routeResponse,
    });
    vi.stubGlobal('fetch', fetchMock);

    render(<AssistantPanel onConfirm={onConfirm} />);

    await user.type(
      screen.getByLabelText('Route request'),
      'Indiranagar to MG Road'
    );
    await user.click(screen.getByRole('button', { name: 'Find places' }));

    const origin = await screen.findByLabelText('Origin');
    const destination = screen.getByLabelText('Destination');
    const confirm = screen.getByRole('button', {
      name: 'Confirm and find route',
    });

    expect(confirm).toBeDisabled();

    await user.selectOptions(origin, '1');
    expect(confirm).toBeDisabled();

    await user.selectOptions(destination, '0');
    expect(confirm).toBeEnabled();

    // The user can correct the model's interpretation before confirming.
    await user.selectOptions(screen.getByLabelText(/Optimize for/), 'time');
    await user.click(screen.getByLabelText('Avoid highways'));
    await user.click(confirm);

    expect(onConfirm).toHaveBeenCalledOnce();
    expect(onConfirm).toHaveBeenCalledWith({
      origin: routeResponse.originCandidates[1],
      destination: routeResponse.destinationCandidates[0],
      mode: 'time',
      avoidHighways: false,
    });

    expect(fetchMock).toHaveBeenCalledWith(
      '/api/assistant/interpret',
      expect.objectContaining({ method: 'POST' })
    );
  });

  it('shows a clarification without offering route confirmation', async () => {
    const user = userEvent.setup();
    const onConfirm = vi.fn();

    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
      ok: true,
      json: async () => ({
        clarification: 'Where are you starting from?',
      }),
    }));

    render(<AssistantPanel onConfirm={onConfirm} />);

    await user.type(screen.getByLabelText('Route request'), 'Go to MG Road');
    await user.click(screen.getByRole('button', { name: 'Find places' }));

    expect(await screen.findByText(/Where are you starting from/))
      .toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Confirm and find route' }))
      .not.toBeInTheDocument();
    expect(onConfirm).not.toHaveBeenCalled();
  });

  it('shows a message when no origin candidates are returned', async () => {
    const user = userEvent.setup();

    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
      ok: true,
      json: async () => ({
        ...routeResponse,
        originCandidates: [],
      }),
    }));

    render(<AssistantPanel onConfirm={vi.fn()} />);

    await user.type(screen.getByLabelText('Route request'), 'Unknown to MG Road');
    await user.click(screen.getByRole('button', { name: 'Find places' }));

    expect(await screen.findByText(/No origin matches found/))
      .toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Confirm and find route' }))
      .toBeDisabled();
  });

  it('shows an error when the assistant service is unavailable', async () => {
    const user = userEvent.setup();

    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
      ok: false,
      status: 503,
    }));

    render(<AssistantPanel onConfirm={vi.fn()} />);

    await user.type(screen.getByLabelText('Route request'), 'A to B');
    await user.click(screen.getByRole('button', { name: 'Find places' }));

    expect(await screen.findByRole('alert'))
      .toHaveTextContent('HTTP 503');
  });
});