# StudyMatch Performance Test Plan (JMeter)

## Prerequisites
- Apache JMeter 5.6+ (`brew install jmeter`)
- StudyMatch backend running locally (`docker compose up -d` and `./mvnw spring-boot:run` on port `8080`) with the `V10` demo dataset loaded. Since #173 the API needs a token: a setUp thread group signs the demo admin (`admin@upt.pt`) in first, and every request sends `Authorization: Bearer <token>`.

## Test Scenarios (`studymatch-load-plan.jmx`)
1. **Baseline (`1` user, `20` iterations):** Measures single-user latency for `GET /api/students`, `GET /api/students/${studentId}/profile` (rotating across `V10` student IDs in `performance/students.csv`), and `GET /api/grouping-contexts`.
2. **Load (`25` concurrent users, `5s` ramp-up, `20` iterations):** Evaluates average, median, p95, throughput, and error rate under concurrent access. Note: the grouping UI triggers one profile request per student (`GET /api/students/{id}/profile`), making it a key bottleneck candidate for `#122` and `#127`.
3. **Pending addition:** `POST /api/grouping-contexts/{id}/generations` will be added once `#110` is merged into `main`.

## How to Run (Non-GUI mode + HTML Dashboard Report)

    jmeter -n -t performance/studymatch-load-plan.jmx -l performance/results.jtl -e -o performance/report

Open `performance/report/index.html` in a browser to inspect the generated HTML dashboard (average, median, p95, throughput, and error rate). Do not commit `results.jtl` or `report/` outputs to Git.

## Results (Baseline vs Load — #122)

### Test Environment
- **Date:** 2026-12-03
- **Hardware / OS:** MacBook Air (macOS)
- **Backend & Database:** Spring Boot `3.5.16` (`localhost:8080`) + MySQL `8.4` in Docker with Flyway migrations `V1`–`V12` (`V10` demo dataset: 25 students, academic history, competencies, and grouping contexts)
- **Tool:** Apache JMeter `5.6.3` (`performance/studymatch-load-plan.jmx`, non-GUI CLI mode)

### Scenario Comparison: Baseline (1 User) vs. Load (25 Concurrent Users)

| Scenario | Endpoint | Samples | Average (ms) | Median (ms) | p95 (ms) | Throughput (req/s) | Error % |
| :--- | :--- | ---: | ---: | ---: | ---: | ---: | ---: |
| Baseline (1 user, 20 loops) | `GET /api/students` | 20 | 7.95 | 3.00 | 5.00 | 46.73 | 0.00% |
| Baseline (1 user, 20 loops) | `GET /api/students/{id}/profile` | 20 | 10.70 | 9.00 | 13.00 | 58.82 | 0.00% |
| Baseline (1 user, 20 loops) | `GET /api/grouping-contexts` | 20 | 3.00 | 3.00 | 3.00 | 65.36 | 0.00% |
| **Baseline (1 user, 20 loops)** | **Total** | **60** | **7.22** | **3.00** | **11.00** | **136.36** | **0.00%** |
| Load (25 users, 5s ramp-up, 20 loops) | `GET /api/students` | 500 | 1.40 | 1.00 | 3.00 | 101.75 | 0.00% |
| Load (25 users, 5s ramp-up, 20 loops) | `GET /api/students/{id}/profile` | 500 | 3.77 | 4.00 | 6.00 | 101.79 | 0.00% |
| Load (25 users, 5s ramp-up, 20 loops) | `GET /api/grouping-contexts` | 500 | 1.22 | 1.00 | 2.00 | 101.96 | 0.00% |
| **Load (25 users, 5s ramp-up, 20 loops)** | **Total** | **1500** | **2.13** | **2.00** | **5.00** | **305.00** | **0.00%** |

### Combined JMeter HTML Dashboard Summary (All 1,560 Requests)

| Endpoint | Samples | Average (ms) | Median (ms) | p95 (ms) | Throughput (req/s) | Error % | APDEX |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `GET /api/grouping-contexts` | 520 | 1.29 | 1.00 | 2.00 | 99.52 | 0.00% | 1.000 |
| `GET /api/students` | 520 | 1.66 | 1.00 | 3.00 | 97.11 | 0.00% | 1.000 |
| `GET /api/students/{id}/profile` | 520 | 4.04 | 4.00 | 8.00 | 98.84 | 0.00% | 1.000 |
| **Total** | **1560** | **2.33** | **2.00** | **5.00** | **291.10** | **0.00%** | **1.000** |

### Conclusion
- **Reliability (`0.00%` error rate):** All `1,560` HTTP requests (`60` baseline + `1,500` load) succeeded with `0` errors and an APDEX score of `1.000` (target threshold `500 ms`).
- **Latency & Concurrency Scaling:** Under `25` concurrent users, combined throughput reached `291.10 req/s` while keeping global `p95` latency at `5.00 ms` (well below any user-perceivable threshold).
- **Bottleneck Identification:** `GET /api/students/{id}/profile` is consistently the heaviest endpoint (`4.04 ms` average, `8.00 ms` `p95` — roughly 2.5x–3x slower than `/api/students` and `/api/grouping-contexts`) because StudyMatch computes competency levels, recency weights, and cold-start blending on demand on every request (`R8`). Even at 25 concurrent users, response times stay under `10 ms` on the `V10` dataset, so no backend performance changes are needed; `#127` focuses on increasing unit test coverage for `AcademicHistoryApiService`.
