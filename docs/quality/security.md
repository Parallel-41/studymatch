# Security Scan and API Testing (#128, #129)

Security verification performed on **2026-12-02** against commit `6a2c013` (`main`) in accordance with brief §12.1 and §12.2.

---

## 1. Automated Passive Scan with OWASP ZAP (#128 — Brief §12.1)

### Execution Steps
1. Started the local MySQL 8.4 database (`docker compose up -d`) and the Spring Boot backend (`./mvnw spring-boot:run`) listening on `http://localhost:8080` with all Flyway migrations (`v1`–`v12`) applied.
2. Executed the official OWASP ZAP baseline passive scan via Docker against the running REST API and exported the HTML report to [`docs/quality/zap-report.html`](./zap-report.html):
   ```bash
   docker run --rm -v "${PWD}/docs/quality:/zap/wrk/:rw" -t ghcr.io/zaproxy/zaproxy:stable \
     zap-baseline.py -t [http://host.docker.internal:8080/api/students](http://host.docker.internal:8080/api/students) -r zap-report.html