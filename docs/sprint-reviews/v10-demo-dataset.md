# Sprint 3 Demo Dataset (`V10__grouping_demo_dataset.sql`)

## Overview
Migration `V10` seeds 26 `LEI` students, 4 additional course units (`WEB1`, `QUAL1`, `MATH1`, `SOFT1`) covering all 6 official competency areas, and a pre-configured 23-student grouping context (`Software Quality Final Project (LEI)`).

## Student Profiles (26 Students)
| Range | Count | Strong Areas | Evidence Type |
|---|---|---|---|
| `V10-S01` – `V10-S06` | 6 | `PROG`, `DB` | Passed `PROG1` & `DB1` (grade `18`) |
| `V10-S07` – `V10-S12` | 6 | `WEB`, `QUAL` | Passed `WEB1` & `QUAL1` (grade `18`) |
| `V10-S13` – `V10-S18` | 6 | `MATH`, `SOFT` | Passed `MATH1` & `SOFT1` (grade `17`) |
| `V10-S19` – `V10-S22` | 4 | Balanced (`PROG`, `WEB`, `SOFT`) | Passed `PROG1`, `WEB1` & `SOFT1` (grade `13`) |
| `V10-S23` – `V10-S25` | 3 | Self-assessed (`PROG`/`WEB`, `QUAL`/`DB`, `SOFT`/`MATH`) | Cold start: self-assessment only (`confidence = 0`, R9) |
| `V10-S26` | 1 | None (`level = null` in all areas) | Cold start: no grades and no self-assessment (R9) |

## Demo Scenarios Supported
- **23-student partition (`5+5+5+4+4`):** The `Software Quality Final Project (LEI)` context includes 20 students with academic evidence (`V10-S01`–`V10-S20`), 2 self-assessment-only students (`V10-S23`, `V10-S24`), and 1 student with no data (`V10-S26`), demonstrating complementary team formation and rule `R9` handling during the Sprint 3 demo.
- **Extra pool (`V10-S21`, `V10-S22`, `V10-S25`):** Available to add or swap participants live and trigger a new generation.
