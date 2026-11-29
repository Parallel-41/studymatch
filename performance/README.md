# StudyMatch Performance Test Plan (JMeter)

## Prerequisites
- Apache JMeter 5.6+ (`brew install jmeter`)
- StudyMatch backend running locally (`docker compose up -d` and `./mvnw spring-boot:run` on port `8080`) with the `V10` demo dataset loaded.

## Test Scenarios (`studymatch-load-plan.jmx`)
1. **Baseline (`1` user, `20` iterations):** Measures single-user latency for `GET /api/students`, `GET /api/students/${studentId}/profile` (rotating across `V10` student IDs in `performance/students.csv`), and `GET /api/grouping-contexts`.
2. **Load (`25` concurrent users, `5s` ramp-up, `20` iterations):** Evaluates average, median, p95, throughput, and error rate under concurrent access. Note: the grouping UI triggers one profile request per student (`GET /api/students/{id}/profile`), making it a key bottleneck candidate for `#122` and `#127`.
3. **Pending addition:** `POST /api/grouping-contexts/{id}/generations` will be added once `#110` is merged into `main`.

## How to Run (Non-GUI mode + HTML Dashboard Report)

    jmeter -n -t performance/studymatch-load-plan.jmx -l performance/results.jtl -e -o performance/report

Open `performance/report/index.html` in a browser to inspect the generated HTML dashboard (average, median, p95, throughput, and error rate). Do not commit `results.jtl` or `report/` outputs to Git.
