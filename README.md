# Shortest Path Finder — Bangalore

A full-stack road-routing project for exploring routes across Bangalore. Select points on an interactive map or describe a trip in natural language; a Java routing engine calculates the route over an in-memory OpenStreetMap road graph.

## Live application

**[Open the Bangalore Shortest Path Finder](https://shortest-path-finder-1.onrender.com)**

The application runs on a free Render web service. After inactivity, the service can sleep and the next visit may take about a minute to wake it. Free hosting and provider quotas are limited, so availability and response times can vary. The assistant requires working Gemini and Geoapify provider configuration; map-click routing does not.

## What the project does

- Displays an interactive Bangalore map with clickable start and destination points.
  - Calculates routes using **Dijkstra**, **A\***, or **Bidirectional Dijkstra**.
  - Optimizes for **distance** or **estimated travel time**, with an optional **Avoid highways** setting.
  - Interprets natural-language route requests with Gemini and suggests places using Geoapify; the user reviews and selects both locations before routing.
  - Caches successful routes in Redis-compatible storage, with a fallback to uncached calculation when the cache is unavailable.
  - Reports snap distances and presents structured errors for points too far from the graph.

## How it works

```text
Map clicks ──────────────────────────────────────────┐
                                                     │
Route description → Gemini intent → Geoapify places  │
                                  → user confirmation│
                                                     ▼
React / Leaflet → Spring Boot API → nearest-node snapping
                                     ↓
                              Redis route cache
                                     ↓ cache miss
                     Dijkstra / A* / Bidirectional Dijkstra
                                     ↓
                   route coordinates and distance or time
                                     ↓
                          route drawn on the map
```

1. **Choose a trip.** Click two map points, or enter a route description. The assistant extracts the intended places and preferences; Geoapify supplies candidate places for you to review. Gemini does not calculate the route.
   2. **Snap to the graph.** The backend loads the Bangalore road graph into compressed sparse row (CSR) arrays and snaps each coordinate to its nearest graph node. Points more than 2 km from the nearest node are rejected.
   3. **Find the route.** On a cache miss, the selected algorithm searches the directed road graph using either road distance or estimated travel time as its cost. Avoid-highways mode excludes the classified road types listed in [Limitations](#limitations).
   4. **Display the result.** The backend returns the route coordinates, optimized metric, and request-specific snap distances; the frontend draws the path. A Redis cache stores successful routes for 15 minutes. If Redis is unavailable, the backend calculates the route without it.

The graph is built from OpenStreetMap data and lives in memory; MongoDB is not part of the routing path. The default classified graph contains **672,361 nodes** and **1,414,707 directed edges**. Travel time is an estimate based on assumed road-type speeds, not live traffic. A nearby snap or suggested place does not guarantee correct road access.

## Tech stack

| Area | Technologies |
|---|---|
| Frontend | React, JavaScript, Vite, custom CSS |
| Map | Leaflet, React Leaflet, OpenStreetMap tiles |
| Backend | Java 17, Spring Boot, REST API |
| Graph and routing | In-memory CSR graph, Dijkstra, A*, Bidirectional Dijkstra |
| AI and place search | Google Gemini API, Geoapify Geocoding API |
| Cache | Redis; Render Key Value for the hosted instance |
| Build and deployment | Maven, npm, Docker, GitHub Actions, Render |
| Tests | JUnit, Mockito, Vitest, React Testing Library |

## Use the application

### Map routing

1. Open the [live application](https://shortest-path-finder-1.onrender.com).
   2. Click the map to choose a start and destination.
   3. Choose an algorithm and optimize for distance or estimated time. Optionally enable **Avoid highways**.
   4. Review the route and snap distances. Click a third point or select **Clear route** to start over.

### Route assistant

1. Describe a Bangalore route in the assistant panel.
   2. Review the interpreted preferences and the suggested origin and destination candidates.
   3. Select both locations and confirm to calculate the route. If none is correct, reject the suggestions, revise the request, or use map clicks.

Provider-supplied confidence scores do not verify a place or entrance. The assistant sends route messages to Gemini and interpreted place names to Geoapify. Do not enter personal, confidential, or sensitive information. Under the Gemini free-tier terms, Google may use submitted content and responses to improve services, and human reviewers may process them; see the [Gemini API terms](https://ai.google.dev/gemini-api/terms).

## Local setup

The published [classified graph binary](https://github.com/ParthSingla01/Shortest-Path-Finder/releases/download/bangalore-graph-261130/bangalore-metro-airport-261130-classified.bin) can be used instead of rebuilding the graph. Place the verified binary at `data/bangalore-metro-airport-261130-classified.bin`, then follow [Start the application](#4-start-the-application). Its SHA-256 is `CC4C7073E66CAAE7ADDD61C930634F98AAB222702B541FFB1E43D8FE812C7F81`. The steps below explain how to rebuild it from source data if desired.

## Requirements

- Docker Desktop with Docker Compose
  - To rebuild the graph or run backend tests outside Docker: IntelliJ IDEA and a Java 17+ JDK
  - An internet connection to download OpenStreetMap data, dependencies, and map tiles
  - For local frontend commands: Node.js 22.13 or newer in the 22.x line, or Node.js 24
  - Gemini and Geoapify API keys for the optional route assistant; ordinary map-click routing does not require them
  - If rebuilding the graph: enough free disk space for the regional PBF, conversion index, JSON, and binary; conversion and building may require substantial time and memory

## 1. Download the road data

The default graph is built from a dated Geofabrik OpenStreetMap extract. Create the project-root `data` directory if it does not exist, then download:

- [Southern Zone snapshot, 2026-11-30](https://download.geofabrik.de/asia/india/southern-zone/southern-zone-261130.osm.pbf)
  - Save as `data/southern-zone-261130.osm.pbf`.
  - Expected SHA-256: `170DA36EF4C881A9860EE11128F54753C40FF33EB49FA495E2971DA78BCFE630`.

Verify the downloaded file from the project root:

```powershell
Get-FileHash data\southern-zone-261130.osm.pbf -Algorithm SHA256
```

The dated snapshot may not remain available indefinitely. If using a different snapshot, record its date and hash; the graph, route results, and benchmark results may change. The large PBF, JSON, index, and graph binary are local files and must not be committed.

## 2. Convert the extract to graph input

The current graph loader reads Overpass-shaped JSON, not PBF. The repository's converter writes highway ways as JSON while using a disk-backed node-location index. It selects ways with at least one node in the rectangle `(south=12.80, west=77.35, north=13.25, east=77.85)`, retaining full geometry for selected ways. A segment crossing the rectangle with no node inside can be missed. This is a download selection area, not a guarantee of complete or routable coverage.

Allow several gigabytes of free disk space and close unnecessary memory-intensive applications. From PowerShell at the project root, run:

```powershell
docker run --rm `
  -v "${PWD}/data:/data" `
  python:3.12-slim `
  sh -c 'set -e
    export DEBIAN_FRONTEND=noninteractive
    apt-get update -qq
    apt-get install -y -qq --no-install-recommends libexpat1
    pip install --no-cache-dir osmium==4.1.1
    python -u /data/pbf_to_overpass.py \
      --source /data/southern-zone-261130.osm.pbf \
      --output /data/bangalore-geofabrik-261130.json.partial \
      --index /data/bangalore-geofabrik-261130.idx \
      --bbox 12.80 77.35 13.25 77.85'
```

For this snapshot, the recorded conversion selected **249,942** highway ways. The converter refuses to overwrite an existing output or index. If conversion fails, do not use its partial output; inspect the error and use fresh output and index filenames for a later attempt.

After a successful conversion, validate the output:

```powershell
docker run --rm `
  -v "${PWD}/data:/data" `
  python:3.12-slim `
  python /data/validate_converter_json.py `
    /data/bangalore-geofabrik-261130.json.partial `
    249942
```

This structural check verifies the converter output, not real-world road access or route completeness. For a different snapshot the expected count may differ; use the count reported by that successful conversion. The validation script's bounding rectangle is specific to this Bangalore extract.

Only after validation succeeds, and only if the destination filename does not already exist, rename the output:

```powershell
if (Test-Path data\bangalore-geofabrik-261130.json) {
    throw 'Destination already exists; choose a new name.'
}
Move-Item data\bangalore-geofabrik-261130.json.partial `
  data\bangalore-geofabrik-261130.json
```

The recorded JSON SHA-256 for the snapshot above is `1E6E1FA9202D324244B3C6AEB4B24DD12C0C7BFA3B22B6DA17DB55D6698D98D1`.

## 3. Build the classified graph

Open the project in IntelliJ and run the `main` method in:

```text
src/main/java/com/parth/routing/graph/GraphBuild.java
```

Configure the working directory as the project root and the program arguments as:

```text
data/bangalore-geofabrik-261130.json data/bangalore-metro-airport-261130-classified.bin
```

`GraphBuild` refuses to overwrite an existing output. The loader reads the JSON into memory; a larger graph may require considerable RAM. One successful build used Java 22 with `-Xmx2048m`, but that is not a guaranteed requirement for every machine. If a build fails, do not use an incomplete output file.

For the recorded input, the resulting graph had 672,361 nodes and 1,414,707 directed edges, with binary SHA-256 `CC4C7073E66CAAE7ADDD61C930634F98AAB222702B541FFB1E43D8FE812C7F81`. Different input or tool versions may produce different results. The original graph can be retained alongside this new file.

## 4. Start the application

From the project root:

```powershell
docker compose up -d --build
```

Open:

- Map: http://localhost:5173
  - Swagger UI (local): http://localhost:8080/swagger-ui/index.html
  - OpenAPI JSON (local): http://localhost:8080/v3/api-docs

The hosted Render image disables Swagger UI and OpenAPI endpoints.

Compose mounts `data` read-only and configures the backend to use `data/bangalore-metro-airport-261130-classified.bin`. The graph is loaded on the first route request. If the binary is missing or invalid, graph-dependent requests fail. The configured place-search bounds are separate from the graph file; update both together if you change the dataset.

To stop the containers:

```powershell
docker compose down
```

## Configuring the local assistant

For local Docker use, set `GEMINI_API_KEY` and `GEOAPIFY_API_KEY` in a local, uncommitted project-root `.env` file or as environment variables in the PowerShell session before starting Compose. `GEMINI_MODEL` is optional; the Compose configuration defaults to `gemini-3.5-flash-lite`. Model availability, quotas, terms, and pricing depend on the provider and your account.

The route message is sent to Gemini, and interpreted place names are sent to Geoapify. Avoid entering sensitive information. Google may use content submitted under its free-tier terms to improve products; check the current [Gemini API terms](https://ai.google.dev/gemini-api/terms) and the applicable provider privacy policies.

Never commit keys or place them in frontend code. Container environment variables can be inspected by someone with access to the Docker daemon. The Compose setup is for local use. The hosted image enables process-local API rate and concurrency limits, but these counters are shared by users and reset on restart; they are not persistent provider spending caps or authentication. Review provider quotas, privacy, access restrictions, and attribution before deploying your own public instance.

## API

Example request:

```text
GET /api/route?startLat=12.975&startLng=77.606&endLat=12.9716&endLng=77.5946&algorithm=dijkstra&mode=distance&avoidHighways=false
```

| Parameter | Values |
|---|---|
| `startLat`, `startLng` | Start coordinates |
| `endLat`, `endLng` | Destination coordinates |
| `algorithm` | `dijkstra`, `astar`, `bidirectional` |
| `mode` | `distance`, `time` |
| `avoidHighways` | `true`, `false` |

The defaults are `dijkstra`, `distance`, and `false`. The response includes the optimized metric, snap distances, and route coordinates. Estimated time uses assumed road-type speeds; it does not use live traffic.

If either point is more than 2 km from its nearest graph node, the endpoint returns HTTP 400 with code `SNAP_TOO_FAR` and boolean `startTooFar` and `endTooFar` fields. A valid point may still have no route to the other snapped node, in which case the routing endpoint returns HTTP 404.

The assistant endpoint is `POST /api/assistant/interpret`, with a JSON request containing a `message` field. It returns either a clarification or an interpreted intent and place candidates for user review.

## Running tests

Run the backend tests under `src/test` in IntelliJ. The normal CI backend job excludes tests tagged `integration`; the full local suite can require graph files or external providers. Live provider tests require their respective keys and may be skipped when the keys are absent. Run graph-specific tests with their expected files present and the project root as the working directory; not every integration test skips automatically if its graph is missing.

For the frontend, from the `frontend` directory:

```powershell
npm.cmd ci
npm.cmd test
npm.cmd run build
```

Frontend tests use mocked services and do not need provider keys. CI runs self-contained backend tests, frontend tests, and the frontend build. CI does not replace local testing against the full graph.

## Route cache

The Docker Compose setup includes Redis as a disposable route cache. Successful routes are cached for 15 minutes using the graph fingerprint, snapped node IDs, algorithm, optimization mode, and avoid-highways setting.

Snap distances are calculated separately for each request. If Redis is unavailable, the backend calculates the route without the cache; requests may take longer while cache operations time out. Restarting Redis clears the cache in the supplied Compose setup.

Redis has no host port published in this local configuration. The supplied Compose setup is intended for local development. The hosted service uses a free Render Key Value instance; its cached data is disposable and can be lost on restart.

## Benchmarks

Recorded measurements and their methodology are in [benchmarks/results.md](benchmarks/results.md). Those results identify the graph and conditions used; do not assume they apply to a different graph. Measure the current graph separately before making new performance claims. The existing benchmark results measure algorithms, not end-to-end API, frontend, or Redis performance.

## Limitations

- This is not a navigation system. OSM access restrictions, turn restrictions, and road rules are not fully modeled, and turn-by-turn directions are not provided.
  - **Avoid highways** excludes `motorway`, `motorway_link`, `trunk`, `trunk_link`, `highway=motorroad`, and ways tagged `motorroad=yes`. A `primary` road is not excluded unless marked `motorroad=yes`. Avoidance is an exclusion, not a penalty.
  - Snapping uses the nearest **node**, not the nearest point on a road edge, and is not avoidance-aware. Points snapped to highway-only nodes may have no route when avoidance is on. Points more than 2 km from the nearest graph node are rejected; closer points are not necessarily connected or inside the source area.
  - The default download rectangle includes the airport area, but selected ways require at least one node inside it. Crossing ways with no node inside may be missed, and routes near the boundary may be incomplete.
  - Assistant search bounds are configured separately from the graph and must be updated when the graph changes. They do not prove that a candidate is correct or routable. They do not enforce geographic coverage for direct route API requests or map clicks.
  - Geocoding can return ambiguous or incorrect candidates, and Gemini can misinterpret requests or unsupported constraints. Review selections and options before routing.
  - Travel times use assumed road-type speeds, not verified speed limits or live traffic.

## Data attribution

Road data is from [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), downloaded through [Geofabrik](https://download.geofabrik.de/). Map tiles require an internet connection and are subject to the [OSM tile usage policy](https://operations.osmfoundation.org/policies/tiles/).

Place search uses [Geoapify](https://www.geoapify.com/). The assistant displays Geoapify credit and provider-returned candidate data-source attribution when available. Review current provider and underlying data-source attribution and licensing requirements for your use.
