import { useEffect, useState } from 'react';
import AssistantPanel from './AssistantPanel';
import { Box, IconButton, SvgIcon } from '@mui/material';
import './app-ui.css';
import {
  CircleMarker,
  MapContainer,
  Polyline,
  TileLayer,
  Tooltip,
  useMap,
  useMapEvents,
} from 'react-leaflet';
import 'leaflet/dist/leaflet.css';

function MapClicks({ onSelect }) {
  useMapEvents({
    click(event) {
      onSelect([event.latlng.lat, event.latlng.lng]);
    },
  });
  return null;
}

function FitSelectedPoints({ points }) {
  const map = useMap();

  useEffect(() => {
    if (points.length === 2) {
      map.fitBounds(points, {
        padding: [40, 40],
        maxZoom: 15,
      });
    }
  }, [map, points]);

  return null;
}

function ResizeMap({ panelOpen }) {
  const map = useMap();

  useEffect(() => {
    // Leaflet needs to recalculate tiles and coordinates after the grid changes.
    const frame = requestAnimationFrame(() => map.invalidateSize({ pan: false }));
    return () => cancelAnimationFrame(frame);
  }, [map, panelOpen]);

  return null;
}

export default function App() {
  const [panelOpen, setPanelOpen] = useState(true);
  const [points, setPoints] = useState([]);
  const [route, setRoute] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
const [algorithm, setAlgorithm] = useState('dijkstra');
const [mode, setMode] = useState('distance');
const [avoidHighways, setAvoidHighways] = useState(false);
  function selectPoint(point) {
    // A third click starts a new route.
    setPoints((current) =>
      current.length >= 2 ? [point] : [...current, point]
    );
  }

  function reset() {
    setPoints([]);
  }

function confirmAssistantRoute(selection) {
  setMode(selection.mode);
  setAvoidHighways(selection.avoidHighways);
  setPoints([
    [selection.origin.lat, selection.origin.lng],
    [selection.destination.lat, selection.destination.lng],
  ]);
}

  useEffect(() => {
    setRoute(null);
    setError('');

    if (points.length !== 2) {
      setLoading(false);
      return;
    }

    const controller = new AbortController();

    async function fetchRoute() {
      setLoading(true);

      const params = new URLSearchParams({
        startLat: points[0][0],
        startLng: points[0][1],
        endLat: points[1][0],
        endLng: points[1][1],
        algorithm,
        mode,
        avoidHighways: String(avoidHighways),
      });

      try {
        const response = await fetch(`/api/route?${params}`, {
          signal: controller.signal,
        });

        if (!response.ok) {
          if (response.status === 400) {
            let body = null;

            try {
              body = await response.json();
            } catch {
              // An unrelated error may not have a JSON response body.
              if (controller.signal.aborted) return;
            }

            if (controller.signal.aborted) return;

            if (
              body?.code === 'SNAP_TOO_FAR' &&
              typeof body.startTooFar === 'boolean' &&
              typeof body.endTooFar === 'boolean'
            ) {
              if (body.startTooFar && body.endTooFar) {
                throw new Error(
                  'Both selected points are more than 2 km from the road graph. Try different points.'
                );
              }

              if (body.startTooFar) {
                throw new Error(
                  'The start point is more than 2 km from the road graph. Try a different start.'
                );
              }

              if (body.endTooFar) {
                throw new Error(
                  'The destination is more than 2 km from the road graph. Try a different destination.'
                );
              }
            }
          }

          if (response.status === 404 && avoidHighways) {
            throw new Error(
              'No route found while avoiding highways. Try different points.'
            );
          }

          throw new Error(
            `Route request failed (HTTP ${response.status}). Try other points.`
          );
        }

        const data = await response.json();
        setRoute(data);
      } catch (err) {
        if (err.name !== 'AbortError') {
          setError(err.message || 'Could not reach the backend.');
        }
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      }
    }

    fetchRoute();
    return () => controller.abort();
  }, [points, algorithm, mode, avoidHighways]);

  return (
    <Box
      className="routing-app"
      sx={{ '&&': { position: 'relative', gridTemplateColumns: panelOpen ? undefined : 'minmax(0, 1fr)' } }}
    >
      <IconButton
        type="button"
        aria-label={panelOpen ? 'Hide panel' : 'Show panel'}
        title={panelOpen ? 'Hide panel' : 'Show panel'}
        aria-controls="route-controls"
        aria-expanded={panelOpen}
        onClick={() => setPanelOpen((open) => !open)}
        sx={{
          '&&': {
            position: 'absolute', zIndex: 1000, top: 12, right: 12,
            width: 36, height: 36, minHeight: 36, padding: 0, margin: 0,
            border: 0, borderRadius: 1, background: '#0e1f32', color: '#d7e6ef',
            '&:hover': { background: '#213c50' },
            '&:focus-visible': { outline: '2px solid #4ee1c1', outlineOffset: 2 },
            '@media (min-width: 801px)': { right: 'auto', left: panelOpen ? 402 : 52 },
          },
        }}
      >
        <SvgIcon fontSize="small" viewBox="0 0 24 24" aria-hidden="true">
          <rect x="3" y="3" width="18" height="18" rx="2" fill="none" stroke="currentColor" strokeWidth="1.7" />
          <path d="M9 3v18" fill="none" stroke="currentColor" strokeWidth="1.7" />
          <path d={panelOpen ? 'm7.1 10-2 2 2 2' : 'm5.1 10 2 2-2 2'} fill="none" stroke="currentColor" strokeWidth="1.3" strokeLinecap="round" strokeLinejoin="round" />
        </SvgIcon>
      </IconButton>
      <div className="route-controls" id="route-controls" hidden={!panelOpen}>
        <h1 style={{ margin: '0 0 0.5rem' }}>
          Shortest Path Finder — Bangalore
        </h1>

        <p style={{ margin: '0 0 0.5rem' }}>
          Click the map to select a start and destination. Click a third time
          to start over.
        </p>
        <p>
          The default Bangalore download area includes the airport area. Coverage
          depends on the graph data, and roads near the boundary may be incomplete.
          Points more than 2 km from a graph node are rejected; a closer snap does
          not guarantee a route or confirm road access.
        </p>
        <AssistantPanel onConfirm={confirmAssistantRoute} />
        <div className="route-options">
        <button onClick={reset}>Clear route</button>
        <label style={{ marginLeft: '1rem' }}>
          Optimize for:{' '}
          <select
            value={mode}
            onChange={(event) => setMode(event.target.value)}
          >
            <option value="distance">Distance</option>
            <option value="time">Estimated time</option>
          </select>
        </label>

        <label style={{ marginLeft: '1rem' }}>
          Algorithm:{' '}
          <select
            value={algorithm}
            onChange={(event) => setAlgorithm(event.target.value)}
          >
            <option value="dijkstra">Dijkstra</option>
            <option value="astar">A*</option>
            <option value="bidirectional">Bidirectional Dijkstra</option>
          </select>
        </label>

        <label style={{ marginLeft: '1rem' }}>
          <input
            type="checkbox"
            checked={avoidHighways}
            onChange={(event) => setAvoidHighways(event.target.checked)}
          />{' '}
          Avoid highways
        </label>
        </div>

        {loading && <p>Finding route...</p>}
        {error && <p role="alert" style={{ color: 'crimson' }}>{error}</p>}

        {route && (
          <p className="route-result">
            {route.distanceMeters != null && (
              <>
                Road distance:{' '}
                <strong>{(route.distanceMeters / 1000).toFixed(2)} km</strong>
              </>
            )}

            {route.estimatedTimeSeconds != null && (
              <>
                Estimated time:{' '}
                <strong>{(route.estimatedTimeSeconds / 60).toFixed(1)} min</strong>
                {' '}(based on assumed road-type speeds; no live traffic)
              </>
            )}

            {' · '}
            Snapped {route.startSnapDistanceMeters.toFixed(0)} m from start
            {' and '}
            {route.endSnapDistanceMeters.toFixed(0)} m from destination.
          </p>
        )}
      </div>

      <Box sx={{ position: 'relative', minWidth: 0, minHeight: 0, height: panelOpen ? '62vh' : '100dvh', '&& .route-map.leaflet-container': { height: '100%' }, '@media (max-width: 800px)': { minHeight: 380 }, '@media (min-width: 801px)': { height: '100%' } }}>
      <MapContainer
        center={[12.9716, 77.5946]}
        zoom={13}
        className="route-map"
      >
        <TileLayer
          url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
          attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
        />

        <MapClicks onSelect={selectPoint} />
        <ResizeMap panelOpen={panelOpen} />
        <FitSelectedPoints points={points} />
        {points.map((point, index) => (
          <CircleMarker
            key={index}
            center={point}
            radius={7}
            pathOptions={{ color: index === 0 ? 'green' : 'red' }}
          >
            <Tooltip permanent>
              {index === 0 ? 'Start' : 'Destination'}
            </Tooltip>
          </CircleMarker>
        ))}

        {route && (
          <Polyline
            positions={route.path.map((point) => [point.lat, point.lng])}
            pathOptions={{ color: 'blue', weight: 5 }}
          />
        )}
      </MapContainer>
      </Box>
    </Box>
  );
}