import { useEffect, useRef, useState } from 'react';

function validCandidate(candidate) {
  return (
    candidate &&
    typeof candidate.label === 'string' &&
    typeof candidate.lat === 'number' &&
    Number.isFinite(candidate.lat) &&
    candidate.lat >= -90 &&
    candidate.lat <= 90 &&
    typeof candidate.lng === 'number' &&
    Number.isFinite(candidate.lng) &&
    candidate.lng >= -180 &&
    candidate.lng <= 180
  );
}

function candidateLabel(candidate) {
  const details = [];

  if (typeof candidate.resultType === 'string' && candidate.resultType.trim()) {
    details.push(`Type: ${candidate.resultType}`);
  }

  if (
    typeof candidate.confidence === 'number' &&
    Number.isFinite(candidate.confidence) &&
    candidate.confidence >= 0 &&
    candidate.confidence <= 1
  ) {
    details.push(`Geoapify confidence: ${candidate.confidence.toFixed(2)} / 1`);
  } else {
    details.push('Geoapify confidence unavailable');
  }

  return `${candidate.label} — ${details.join('; ')}`;
}

export default function AssistantPanel({ onConfirm }) {
  const [message, setMessage] = useState('');
  const [result, setResult] = useState(null);
  const [originIndex, setOriginIndex] = useState('');
  const [destinationIndex, setDestinationIndex] = useState('');
  const [reviewMode, setReviewMode] = useState('distance');
  const [reviewAvoid, setReviewAvoid] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const requestRef = useRef(null);
  const [retryHelp, setRetryHelp] = useState(false);
  const messageRef = useRef(null);

  useEffect(() => {
    return () => requestRef.current?.abort();
  }, []);

  function updateMessage(value) {
    // Invalidate results and cancel any request for the previous message.
    requestRef.current?.abort();
    requestRef.current = null;
    setMessage(value);
    setResult(null);
    setOriginIndex('');
    setDestinationIndex('');
    setLoading(false);
    setError('');
  }

  async function submit(event) {
    event.preventDefault();
    setRetryHelp(false);
    if (!message.trim()) {
      setError('Enter a route request.');
      return;
    }

    requestRef.current?.abort();
    const controller = new AbortController();
    requestRef.current = controller;

    setResult(null);
    setOriginIndex('');
    setDestinationIndex('');
    setError('');
    setLoading(true);

    try {
      const response = await fetch('/api/assistant/interpret', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ message: message.trim() }),
        signal: controller.signal,
      });

      if (!response.ok) {
        throw new Error(
          `Assistant request failed (HTTP ${response.status}). Please try again.`
        );
      }

      const data = await response.json();
      if (controller.signal.aborted) return;

      if (typeof data.clarification === 'string' && data.clarification.trim()) {
        setResult({ clarification: data.clarification });
        return;
      }

      const intent = data.intent;
      if (
        !intent ||
        typeof intent.origin !== 'string' ||
        typeof intent.destination !== 'string' ||
        !['distance', 'time'].includes(intent.mode) ||
        typeof intent.avoidHighways !== 'boolean' ||
        !Array.isArray(data.originCandidates) ||
        !Array.isArray(data.destinationCandidates)
      ) {
        throw new Error('The assistant returned an unexpected response.');
      }

      setResult({
        intent,
        origins: data.originCandidates.filter(validCandidate),
        destinations: data.destinationCandidates.filter(validCandidate),
      });
      setReviewMode(intent.mode);
      setReviewAvoid(intent.avoidHighways);
    } catch (err) {
      if (!controller.signal.aborted) {
        setError(err.message || 'Could not reach the assistant.');
      }
    } finally {
      if (requestRef.current === controller) {
        requestRef.current = null;
        setLoading(false);
      }
    }
  }

  function confirm() {
    if (!result?.intent || originIndex === '' || destinationIndex === '') {
      return;
    }

    const origin = result.origins[Number(originIndex)];
    const destination = result.destinations[Number(destinationIndex)];

    if (!validCandidate(origin) || !validCandidate(destination)) {
      setError('Please select valid locations.');
      return;
    }

    onConfirm({
      origin,
      destination,
      mode: reviewMode,
      avoidHighways: reviewAvoid,
    });
  }

function rejectCandidates() {
  setResult(null);
  setOriginIndex('');
  setDestinationIndex('');
  setError('');
  setRetryHelp(true);
  messageRef.current?.focus();
}

  return (
    <section className="assistant-panel" aria-labelledby="assistant-title">
      <h2 id="assistant-title" style={{ marginTop: 0 }}>
        Route assistant
      </h2>

      <p>
        Your request is sent to Google Gemini, and place names are sent to
        Geoapify. Google may use free-tier requests and responses to improve its
        services, and human reviewers may process them. Do not enter personal,
        confidential, or sensitive information.
      </p>

      <p>
        Place search powered by{' '}
        <a href="https://www.geoapify.com/" target="_blank" rel="noopener noreferrer">
          Geoapify
        </a>.
      </p>

      <form onSubmit={submit}>
        <label htmlFor="assistant-message">Route request</label>
        <br />
        <textarea
        ref={messageRef}
          id="assistant-message"
          value={message}
          onChange={(event) => updateMessage(event.target.value)}
          maxLength={1000}
          rows={3}
          style={{ width: '100%', maxWidth: '650px' }}
          placeholder="For example: Indiranagar Metro Station to MG Road Metro Station, avoiding highways"
        />
        <br />
        <button type="submit" disabled={loading}>
          {loading ? 'Finding places...' : 'Find places'}
        </button>
      </form>

      {retryHelp && (
        <p role="status">
          Edit the request above with a clearer place name, then select Find places
          again. Alternatively, use Clear route and select both points on the map.
          Any route already shown has not changed.
        </p>
      )}

      {loading && <p role="status">Interpreting request and searching places...</p>}
      {error && <p role="alert" style={{ color: 'crimson' }}>{error}</p>}

      {result?.clarification && (
        <p>
          {result.clarification}
          {' '}Please update your request above and include both places.
        </p>
      )}

      {result?.intent && (
        <div>
          <p>
            <strong>Review the interpretation:</strong> {result.intent.origin}
            {' → '}{result.intent.destination}
          </p>

          <p>
            Select the correct locations below. Search results may be outside
            the current road graph.
          </p>

          {result.origins.length === 0 && (
            <p>No origin matches found. Try a more specific request.</p>
          )}

          {result.destinations.length === 0 && (
            <p>No destination matches found. Try a more specific request.</p>
          )}

            <p>
              Geoapify confidence is a provider score, not verification that a place
              or entrance is correct. Review the full label before selecting it.
            </p>
          <p>
            Place-data attribution:{' '}
            {Array.from(new Set(
              [...result.origins, ...result.destinations]
                .map((candidate) => candidate.sourceAttribution)
                .filter((credit) => typeof credit === 'string' && credit.trim())
            )).join('; ') || 'Data-source attribution unavailable'}
          </p>
          <label htmlFor="assistant-origin">Origin</label>
          <br />
          <select
            id="assistant-origin"
            value={originIndex}
            onChange={(event) => setOriginIndex(event.target.value)}
          >
            <option value="">Select an origin</option>
            {result.origins.map((candidate, index) => (
              <option key={index} value={String(index)}>
                {candidateLabel(candidate)}
              </option>
            ))}
          </select>

          <br /><br />

          <label htmlFor="assistant-destination">Destination</label>
          <br />
          <select
            id="assistant-destination"
            value={destinationIndex}
            onChange={(event) => setDestinationIndex(event.target.value)}
          >
            <option value="">Select a destination</option>
            {result.destinations.map((candidate, index) => (
              <option key={index} value={String(index)}>
                {candidateLabel(candidate)}
              </option>
            ))}
          </select>

          <br /><br />

          <label>
            Optimize for:{' '}
            <select
              value={reviewMode}
              onChange={(event) => setReviewMode(event.target.value)}
            >
              <option value="distance">Distance</option>
              <option value="time">Estimated time</option>
            </select>
          </label>

          <label style={{ marginLeft: '1rem' }}>
            <input
              type="checkbox"
              checked={reviewAvoid}
              onChange={(event) => setReviewAvoid(event.target.checked)}
            />{' '}
            Avoid highways
          </label>

          <br /><br />

          <button
            type="button"
            onClick={confirm}
            disabled={originIndex === '' || destinationIndex === ''}
          >
            Confirm and find route
          </button>
                    {' '}
                    <button type="button" onClick={rejectCandidates}>
                      None of these locations is correct
                    </button>
        </div>
      )}
    </section>
  );
}