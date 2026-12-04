# Shortest Path Finder — Bangalore

A routing prototype built with Java, Spring Boot, React, Leaflet, and
OpenStreetMap data. It finds routes through an in-memory road graph.

## Features

- Dijkstra, A*, and bidirectional Dijkstra routing
- Optimize for road distance or estimated travel time
- Optional **Avoid highways** setting
- Click-to-route map with nearest-node snapping
- REST API and Swagger UI
- Docker Compose, automated tests, and GitHub Actions

The routing graph uses compressed sparse row (CSR) arrays in memory. MongoDB
is not used to calculate routes.

## Requirements

- Docker Desktop with Docker Compose
- IntelliJ IDEA and a Java 17+ JDK to build the graph
- An internet connection to download OpenStreetMap data and map tiles

## 1. Download road data

Create a `data` directory in the project root.

Use [Overpass Turbo](https://overpass-turbo.eu/) to run this example query for
a central Bangalore area:

```text
[out:json][timeout:300];
way["highway"](12.90,77.45,13.05,77.75);
out geom;
```

Export the result as **raw Overpass JSON** and save it as:

```text
data/bangalore.json
```

The file must contain an `elements` array with way nodes, tags, and geometry.
A GeoJSON `FeatureCollection` is not the format expected by this loader.

This example bounding box covers central Bangalore, **not the airport**.
A different bounding box or download date can produce different graph counts
and routes. Public Overpass servers may occasionally be busy.

## 2. Build the classified graph

Open the project in IntelliJ and let it load the Maven project.

Run the `main` method in:

```text
src/main/java/com/parth/routing/graph/GraphBuild.java
```

Set the run configuration's:

- **Working directory:** the project root
- **Program arguments:**

```text
data/bangalore.json data/bangalore-classified.bin
```

`GraphBuild` refuses to overwrite an existing output file. If the output
already exists, choose a different path or back it up before rebuilding.

The JSON and graph binary are local data files and are not included in Git.

## 3. Start the application

From the project root:

```powershell
docker compose up -d --build
```

Open:

- Map: http://localhost:5173
- Swagger UI: http://localhost:8080/swagger-ui/index.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs

Docker Compose mounts `data` read-only and configures the backend to use
`data/bangalore-classified.bin`. The graph is loaded on the first route
request. The backend returns an error if the file is missing or invalid.

To stop the containers:

```powershell
docker compose down
```

## Using the map

1. Click the map once for a start point and again for a destination.
2. Choose an algorithm and whether to optimize distance or estimated time.
3. Optionally select **Avoid highways**.
4. Click a third point to start a new route, or use **Clear route**.

The app snaps each point to a graph node and displays the snap distances.

## API

Example request:

```text
GET /api/route?startLat=12.975&startLng=77.606&endLat=12.9716&endLng=77.5946&algorithm=dijkstra&mode=distance&avoidHighways=false
```

Parameters:

| Parameter | Values |
|---|---|
| `startLat`, `startLng` | Start coordinates |
| `endLat`, `endLng` | Destination coordinates |
| `algorithm` | `dijkstra`, `astar`, `bidirectional` |
| `mode` | `distance`, `time` |
| `avoidHighways` | `true`, `false` |

The defaults are `dijkstra`, `distance`, and `false`. The response includes
the optimized metric, snap distances, and route coordinates. Estimated time
uses assumed speeds; it does not use live traffic.

## Running tests

Open the project in IntelliJ and run the tests under `src/test`.

Some integration tests require local data files. The classified graph
inspection test requires `data/bangalore-classified.bin`; tests that need
Bangalore JSON or binaries may be skipped when those files are absent. CI
does not replace local testing against the full graph.

## Route assistant

The route assistant uses Gemini to interpret a request and Geoapify to search
for places. Review the interpreted options and select both locations before
confirming. The existing Java routing engine calculates the route.

The message is sent to Gemini, and extracted place names are sent to Geoapify.
Avoid entering sensitive information. Provider availability, quotas, terms,
and pricing depend on your account.

For local Docker use, set `GEMINI_API_KEY` and `GEOAPIFY_API_KEY` as
environment variables in the PowerShell session before starting Compose.
The keys are not needed for ordinary map-click routing.

Never commit keys or put them in frontend code. Container environment
variables can be inspected by someone with access to the Docker daemon.
The assistant endpoint in this setup is intended for local use; public
deployment requires additional access and abuse controls.

Place search results may be ambiguous or outside the loaded graph. The
assistant can also misinterpret a request, so review its selections and
options before routing.

## Route cache

The Docker Compose setup includes Redis as a disposable route cache.
Successful routes are cached for 15 minutes using the graph fingerprint,
snapped node IDs, algorithm, optimization mode, and avoid-highways setting.

Snap distances are calculated separately for each request. If Redis is
unavailable, the backend calculates the route without the cache; requests
may take longer while cache operations time out. Restarting Redis clears
the cache in the supplied Compose setup.

Redis has no host port published in this local configuration. The supplied
setup is intended for local development, not production.

## Limitations

- This is a prototype, not a navigation system. OSM access restrictions,
  turn restrictions, and road rules are not fully modeled.
- **Avoid highways** excludes `motorway`, `trunk`, their link roads, and ways
  marked `motorroad=yes`. It does not exclude every major road.
- Snapping uses the nearest **node**, not the nearest point on a road edge.
  Points snapped to highway-only nodes may have no route when avoidance is on.
- Points more than 2 km from the nearest graph node are rejected.
- Coverage depends on the downloaded bounding box.
- Travel times are estimates based on assumed road-type speeds.

## Data attribution

Road data is from [OpenStreetMap](https://www.openstreetmap.org/copyright)
contributors, downloaded through Overpass. Map tiles require an internet
connection.