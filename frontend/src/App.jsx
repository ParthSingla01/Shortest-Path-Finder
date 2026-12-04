import { useEffect, useState } from 'react';
import AssistantPanel from './AssistantPanel';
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

export default function App() {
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
    <div style={{ fontFamily: 'system-ui, sans-serif' }}>
      <div style={{ padding: '1rem' }}>
        <h1 style={{ margin: '0 0 0.5rem' }}>
          Shortest Path Finder — Bangalore
        </h1>

        <p style={{ margin: '0 0 0.5rem' }}>
          Click the map to select a start and destination. Click a third time
          to start over.
        </p>
        <AssistantPanel onConfirm={confirmAssistantRoute} />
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

        {loading && <p>Finding route...</p>}
        {error && <p style={{ color: 'crimson' }}>{error}</p>}

        {route && (
          <p>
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

      <MapContainer
        center={[12.9716, 77.5946]}
        zoom={13}
        style={{ height: '75vh', width: '100%' }}
      >
        <TileLayer
          url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
          attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
        />

        <MapClicks onSelect={selectPoint} />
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
    </div>
  );
}