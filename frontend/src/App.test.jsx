// @vitest-environment jsdom

import '@testing-library/jest-dom/vitest';
import { afterEach, expect, it, vi } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from './App';

const mapMock = vi.hoisted(() => ({
  fitBounds: vi.fn(),
  invalidateSize: vi.fn(),
}));

vi.mock('react-leaflet', () => ({
  MapContainer: ({ children }) => <div>{children}</div>,
  CircleMarker: ({ children }) => <div>{children}</div>,
  Tooltip: ({ children }) => <span>{children}</span>,
  TileLayer: () => null,
  Polyline: ({ positions }) => (
    <div data-testid="route-polyline" data-positions={JSON.stringify(positions)} />
  ),
  useMap: () => mapMock,
  useMapEvents: vi.fn(),
}));

vi.mock('./AssistantPanel', () => ({
  default: ({ onConfirm }) => (
    <button
      onClick={() => onConfirm({
        origin: { label: 'Origin', lat: 12.978, lng: 77.638 },
        destination: { label: 'Destination', lat: 12.975, lng: 77.606 },
        mode: 'time',
        avoidHighways: true,
      })}
    >
      Confirm mock route
    </button>
  ),
}));

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
  vi.clearAllMocks();
});

it('uses the confirmed assistant selection to request and render a route', async () => {
  const user = userEvent.setup();

  const fetchMock = vi.fn().mockResolvedValue({
    ok: true,
    json: async () => ({
      distanceMeters: null,
      estimatedTimeSeconds: 600,
      startSnapDistanceMeters: 17,
      endSnapDistanceMeters: 5,
      path: [
        { lat: 12.978, lng: 77.638 },
        { lat: 12.975, lng: 77.606 },
      ],
    }),
  });

  vi.stubGlobal('fetch', fetchMock);

  render(<App />);
  await user.click(screen.getByRole('button', { name: 'Confirm mock route' }));

  const polyline = await screen.findByTestId('route-polyline');

  expect(polyline).toHaveAttribute(
    'data-positions',
    JSON.stringify([[12.978, 77.638], [12.975, 77.606]])
  );
  expect(screen.getByText('10.0 min')).toBeInTheDocument();

  expect(fetchMock).toHaveBeenCalledOnce();
  const requestUrl = fetchMock.mock.calls[0][0];
  const params = new URLSearchParams(requestUrl.split('?')[1]);

  expect(requestUrl.startsWith('/api/route?')).toBe(true);
  expect(params.get('startLat')).toBe('12.978');
  expect(params.get('startLng')).toBe('77.638');
  expect(params.get('endLat')).toBe('12.975');
  expect(params.get('endLng')).toBe('77.606');
  expect(params.get('algorithm')).toBe('dijkstra');
  expect(params.get('mode')).toBe('time');
  expect(params.get('avoidHighways')).toBe('true');

  expect(mapMock.fitBounds).toHaveBeenCalledWith(
    [[12.978, 77.638], [12.975, 77.606]],
    { padding: [40, 40], maxZoom: 15 }
  );
});

it.each([
  [
    { startTooFar: true, endTooFar: false },
    /start point is more than 2 km/i,
  ],
  [
    { startTooFar: false, endTooFar: true },
    /destination is more than 2 km/i,
  ],
  [
    { startTooFar: true, endTooFar: true },
    /both selected points are more than 2 km/i,
  ],
])('shows the appropriate snap-distance error', async (flags, message) => {
  const user = userEvent.setup();

  vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
    ok: false,
    status: 400,
    json: async () => ({ code: 'SNAP_TOO_FAR', ...flags }),
  }));

  render(<App />);
  await user.click(screen.getByRole('button', { name: 'Confirm mock route' }));

  expect(await screen.findByRole('alert')).toHaveTextContent(message);
  expect(screen.queryByTestId('route-polyline')).not.toBeInTheDocument();
});

it('does not treat an unrelated HTTP 400 as a snap-distance error', async () => {
  const user = userEvent.setup();

  vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
    ok: false,
    status: 400,
    json: async () => ({ code: 'OTHER_ERROR' }),
  }));

  render(<App />);
  await user.click(screen.getByRole('button', { name: 'Confirm mock route' }));

  expect(await screen.findByRole('alert'))
    .toHaveTextContent('Route request failed (HTTP 400)');
});

it('explains the default download area and its limitations', () => {
  render(<App />);

  const notice = screen.getByText(
    /default Bangalore download area includes the airport area/i
  );

  expect(notice).toHaveTextContent(/roads near the boundary may be incomplete/i);
  expect(notice).toHaveTextContent(
    /points more than 2 km from a graph node are rejected/i
  );
  expect(notice).toHaveTextContent(
    /a closer snap does not guarantee a route or confirm road access/i
  );
});
it('hides and restores the controls without losing selections', async () => {
  const user = userEvent.setup();
  render(<App />);
  await user.selectOptions(screen.getByLabelText(/Optimize for/i), 'time');
  const toggle = screen.getByRole('button', { name: 'Hide panel' });
  expect(toggle).toHaveAttribute('aria-expanded', 'true');
  await user.click(toggle);
  expect(screen.getByRole('button', { name: 'Show panel' })).toHaveAttribute('aria-expanded', 'false');
  expect(screen.getByLabelText(/Optimize for/i)).not.toBeVisible();
  await user.click(screen.getByRole('button', { name: 'Show panel' }));
  expect(screen.getByLabelText(/Optimize for/i)).toHaveValue('time');
});
