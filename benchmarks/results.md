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

## Bangalore metro and airport-area graph — algorithm benchmarks

These measurements are separate from the older graph results above. They use the classified graph built from the 2026-11-30 Geofabrik Southern Zone extract; its selection rectangle includes the Bangalore airport area but does not guarantee complete coverage or access.

### Graph and environment

- Graph: `data/bangalore-metro-airport-261130-classified.bin`
- Graph size: 672,361 nodes and 1,414,707 directed edges
- Binary SHA-256: `CC4C7073E66CAAE7ADDD61C930634F98AAB222702B541FFB1E43D8FE812C7F81`
- In-memory graph fingerprint printed by the harness: `61a231bef7ab75e5c77a155b0d1a5a5c897c80206653e59540e9774752e28881`
- Java: 22.0.1; Windows 11 amd64
- Harness: `DistanceRoutingBenchmark` or `TimeRoutingBenchmark`; 50 warmup pairs followed by 1,000 measured random node pairs; seed 2026; algorithm order rotates between pairs.
- Median and p95 include reachable and unreachable pairs and route reconstruction where applicable. Timings exclude graph loading, reverse-graph construction, coordinate snapping, HTTP, Redis, and the frontend. These are algorithm measurements, not end-to-end application latency.

### Recorded runs

| Mode | Avoid highways | Reachable / unreachable | Disagreements | Dijkstra median / p95 (ms) | A* median / p95 (ms) | Bidirectional Dijkstra median / p95 (ms) |
|---|---|---|---:|---|---|---|
| Distance | No | 973 / 27 | 0 | 112.584 / 214.329 | 29.071 / 124.851 | 75.526 / 166.428 |
| Distance | Yes | 906 / 94 | 0 | 92.734 / 172.504 | 25.516 / 199.691 | 54.426 / 130.906 |
| Time | No | 973 / 27 | 0 | 106.050 / 196.580 | 55.279 / 203.674 | 54.312 / 135.825 |
| Time | Yes | Not recorded | — | — | — | — |

An additional output was supplied with `avoidHighways=false`, 973 reachable, 27 unreachable, and 0 disagreements: Dijkstra 94.981 / 175.493 ms, A* 23.911 / 101.423 ms, and bidirectional Dijkstra 62.123 / 134.706 ms (median / p95). Its benchmark class was not explicitly confirmed, so it is retained here but not assigned to a mode or combined with the table above.

The distance and time tables above contain one identified run per configuration. These figures are sensitive to JVM warmup, machine load, memory, and the sampled pairs; they are not JMH measurements. A disagreement means a difference from Dijkstra in reachability or in the optimized cost beyond the harness's 0.01-meter or 0.01-second tolerance. Agreement on these sampled pairs is not an independent proof of correctness. The same seed does not generate identical node pairs across graphs of different sizes; do not treat these results as a direct controlled comparison with the older graph.

### Reproducing the recorded configurations

Run each benchmark's `main` method in IntelliJ with the project root as the working directory and the selected graph as the fourth argument. The recorded runs were requested with `-Xmx2048m`; confirm the run configuration when reproducing.

```text
# DistanceRoutingBenchmark — highways allowed
1000 2026 false data/bangalore-metro-airport-261130-classified.bin

# DistanceRoutingBenchmark — avoid highways
1000 2026 true data/bangalore-metro-airport-261130-classified.bin

# TimeRoutingBenchmark — highways allowed
1000 2026 false data/bangalore-metro-airport-261130-classified.bin
```

Run benchmarks sequentially under comparable machine conditions. For the missing time/avoid-highways configuration, use `TimeRoutingBenchmark` with the third argument set to `true`; record its actual output before making claims about that configuration.
