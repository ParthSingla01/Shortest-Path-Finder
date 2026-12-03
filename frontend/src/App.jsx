import { MapContainer, TileLayer } from 'react-leaflet';
import 'leaflet/dist/leaflet.css';

export default function App() {
  return (
    <div style={{ fontFamily: 'system-ui, sans-serif' }}>
      <h1 style={{ padding: '1rem', margin: 0 }}>Shortest Path Finder — Bangalore</h1>
      <p style={{ padding: '0 1rem', margin: '0.25rem 0 0.75rem' }}>
        Phase 0 scaffold — static map preview. Click-to-route arrives in Phase 4.
      </p>
      <MapContainer
        center={[12.9716, 77.5946]} // MG Road area, Bangalore
        zoom={12}
        style={{ height: 'calc(100vh - 110px)', width: '100%' }}
      >
        <TileLayer
          url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
          attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
        />
      </MapContainer>
    </div>
  );
}