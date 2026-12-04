# Bangalore routing benchmark

## Setup

- Graph: 264,710 nodes and 564,513 directed edges
- Graph fingerprint (SHA-256 of graph contents):
  `157c45a1ca838f711aa43102780d8fa1887402ff6bcb846f1437c1d38575398b`
- CPU: AMD Ryzen 7 5700U with Radeon Graphics
- OS: Windows 11 amd64
- Java: 22.0.1
- Sample: 1,000 randomly selected node pairs per run, seed 2026
- Warmup: 50 pairs per run
- Algorithm order rotated between measured pairs
- One run per configuration

## Results

Times are milliseconds. The median uses the lower middle value for an even
number of samples; p95 uses the nearest-rank method.

| Mode | Avoid highways | Algorithm | Median | p95 |
|---|---|---|---:|---:|
| Distance | No | Dijkstra | 28.945 | 58.179 |
| Distance | No | A* | 9.963 | 50.055 |
| Distance | No | Bidirectional Dijkstra | 24.504 | 67.673 |
| Distance | Yes | Dijkstra | 34.063 | 68.768 |
| Distance | Yes | A* | 10.781 | 91.619 |
| Distance | Yes | Bidirectional Dijkstra | 20.519 | 58.149 |
| Estimated time | No | Dijkstra | 38.393 | 78.292 |
| Estimated time | No | A* | 21.842 | 97.509 |
| Estimated time | No | Bidirectional Dijkstra | 18.978 | 63.087 |
| Estimated time | Yes | Dijkstra | 35.012 | 72.156 |
| Estimated time | Yes | A* | 26.994 | 94.556 |
| Estimated time | Yes | Bidirectional Dijkstra | 19.431 | 54.657 |

For each mode, the no-avoidance run had 960 reachable and 40 unreachable
pairs; the avoidance run had 890 reachable and 110 unreachable pairs.
The algorithms had zero reported reachability or cost disagreements in
these runs.

## Scope and limitations

- Timings include the algorithm calls and path reconstruction for reachable
  routes. They include searches for unreachable pairs.
- Timings exclude graph loading, reverse-graph construction, snapping, HTTP,
  Redis, and frontend work. These are not end-to-end API latencies.
- The same seed produces the same sampled pairs across the configurations,
  but separate runs can be affected by JVM and system conditions.
- The harness compares reachability and optimized costs against Dijkstra,
  within 0.01 meters or 0.01 seconds. It does not independently validate
  every returned path or prove correctness for all inputs.
- Estimated travel times use assumed road-type speeds, not live traffic.
- These are exploratory single-run results, not a guarantee of performance
  on other machines, graphs, or workloads.

## Reproducing

Build `data/bangalore-classified.bin` as described in the main README.
In IntelliJ, run each benchmark's `main` method with the project root as
the working directory. Use Java 22.0.1 for the closest comparison.

Run `DistanceRoutingBenchmark` with:

    1000 2026 false
    1000 2026 true

Run `TimeRoutingBenchmark` with the same two argument sets.

Check the printed graph fingerprint: a different graph can produce different
routes and timings even when the node and edge counts match.