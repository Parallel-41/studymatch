-- Sprint 3 (#112): Demo dataset for automatic group formation (depends on V9)

-- 1. Unidades curriculares de LEI para cubrir las 4 áreas restantes (PROG1 y DB1 ya existen desde V7)
INSERT INTO course_unit (code, name, curricular_year, semester, ects, degree_program_id)
SELECT 'WEB1', 'Desenvolvimento Web', 2, 2, 6, id FROM degree_program WHERE code = 'LEI'
UNION ALL
SELECT 'QUAL1', 'Qualidade de Software', 3, 1, 6, id FROM degree_program WHERE code = 'LEI'
UNION ALL
SELECT 'MATH1', 'Matemática Discreta', 1, 1, 6, id FROM degree_program WHERE code = 'LEI'
UNION ALL
SELECT 'SOFT1', 'Gestão e Comunicação de Projetos', 2, 2, 6, id FROM degree_program WHERE code = 'LEI';

-- 2. Pesos de competencias en ]0, 1] usando los códigos oficiales del catálogo (V4)
INSERT INTO course_unit_competency (course_unit_code, competency_code, weight) VALUES
                                                                                   ('WEB1', 'WEB_FE', 0.5),
                                                                                   ('WEB1', 'WEB_BE', 0.5),
                                                                                   ('QUAL1', 'QUAL_TEST', 0.4),
                                                                                   ('QUAL1', 'QUAL_CI', 0.3),
                                                                                   ('QUAL1', 'QUAL_REQ', 0.3),
                                                                                   ('MATH1', 'MATH_DISC', 0.6),
                                                                                   ('MATH1', 'MATH_STAT', 0.4),
                                                                                   ('SOFT1', 'SOFT_COMM', 0.4),
                                                                                   ('SOFT1', 'SOFT_TEAM', 0.4),
                                                                                   ('SOFT1', 'SOFT_LEAD', 0.2);

-- 3. 26 alumnos de demostración (22 con historial variado + 4 en cold start)
INSERT INTO student (number, name, email, registration_year, degree_program_id)
SELECT v.num, v.full_name, v.mail, v.reg_year, dp.id
FROM degree_program dp
         CROSS JOIN (
    -- Perfil A: Fuertes en PROG y DB (6 alumnos)
    SELECT 'V10-S01' AS num, 'Beatriz Almeida' AS full_name, 'v10.s01@upt.pt' AS mail, 2024 AS reg_year UNION ALL
    SELECT 'V10-S02', 'Tiago Fernandes', 'v10.s02@upt.pt', 2024 UNION ALL
    SELECT 'V10-S03', 'Inês Carvalho', 'v10.s03@upt.pt', 2024 UNION ALL
    SELECT 'V10-S04', 'Gonçalo Ribeiro', 'v10.s04@upt.pt', 2024 UNION ALL
    SELECT 'V10-S05', 'Mariana Sousa', 'v10.s05@upt.pt', 2024 UNION ALL
    SELECT 'V10-S06', 'Diogo Martins', 'v10.s06@upt.pt', 2024 UNION ALL
    -- Perfil B: Fuertes en WEB y QUAL (6 alumnos)
    SELECT 'V10-S07', 'Sofia Rodrigues', 'v10.s07@upt.pt', 2024 UNION ALL
    SELECT 'V10-S08', 'João Pereira', 'v10.s08@upt.pt', 2024 UNION ALL
    SELECT 'V10-S09', 'Carolina Costa', 'v10.s09@upt.pt', 2024 UNION ALL
    SELECT 'V10-S10', 'Pedro Silva', 'v10.s10@upt.pt', 2024 UNION ALL
    SELECT 'V10-S11', 'Ana Ferreira', 'v10.s11@upt.pt', 2024 UNION ALL
    SELECT 'V10-S12', 'Rui Santos', 'v10.s12@upt.pt', 2024 UNION ALL
    -- Perfil C: Fuertes en MATH y SOFT (6 alumnos)
    SELECT 'V10-S13', 'Marta Oliveira', 'v10.s13@upt.pt', 2024 UNION ALL
    SELECT 'V10-S14', 'André Mendes', 'v10.s14@upt.pt', 2024 UNION ALL
    SELECT 'V10-S15', 'Catarina Lopes', 'v10.s15@upt.pt', 2024 UNION ALL
    SELECT 'V10-S16', 'Nuno Marques', 'v10.s16@upt.pt', 2024 UNION ALL
    SELECT 'V10-S17', 'Filipa Pinto', 'v10.s17@upt.pt', 2024 UNION ALL
    SELECT 'V10-S18', 'Miguel Gomes', 'v10.s18@upt.pt', 2024 UNION ALL
    -- Perfil D: Mix equilibrado / nota media (4 alumnos)
    SELECT 'V10-S19', 'Leonor Dias', 'v10.s19@upt.pt', 2025 UNION ALL
    SELECT 'V10-S20', 'Tomás Neves', 'v10.s20@upt.pt', 2025 UNION ALL
    SELECT 'V10-S21', 'Clara Monteiro', 'v10.s21@upt.pt', 2025 UNION ALL
    SELECT 'V10-S22', 'Vasco Moreira', 'v10.s22@upt.pt', 2025 UNION ALL
    -- Perfil E: Cold start (4 alumnos sin notas ni historial académico)
    SELECT 'V10-S23', 'Helena Cruz', 'v10.s23@upt.pt', 2026 UNION ALL
    SELECT 'V10-S24', 'Lucas Teixeira', 'v10.s24@upt.pt', 2026 UNION ALL
    SELECT 'V10-S25', 'Matilde Rocha', 'v10.s25@upt.pt', 2026 UNION ALL
    SELECT 'V10-S26', 'Rafael Cunha', 'v10.s26@upt.pt', 2026
) v
WHERE dp.code = 'LEI';

-- 4. Matrículas en 2024/25 para los 22 alumnos con historial
INSERT INTO enrolment (student_id, course_unit_id, academic_year, status)
SELECT s.id, cu.id, '2024/25', 'PASSED'
FROM student s
         JOIN course_unit cu ON (
    (s.number IN ('V10-S01','V10-S02','V10-S03','V10-S04','V10-S05','V10-S06') AND cu.code IN ('PROG1', 'DB1')) OR
    (s.number IN ('V10-S07','V10-S08','V10-S09','V10-S10','V10-S11','V10-S12') AND cu.code IN ('WEB1', 'QUAL1')) OR
    (s.number IN ('V10-S13','V10-S14','V10-S15','V10-S16','V10-S17','V10-S18') AND cu.code IN ('MATH1', 'SOFT1')) OR
    (s.number IN ('V10-S19','V10-S20','V10-S21','V10-S22') AND cu.code IN ('PROG1', 'WEB1', 'SOFT1'))
    );

-- 5. Intentos aprobados (notas altas en sus áreas fuertes y medias en el grupo mixto)
INSERT INTO attempt (enrolment_id, season, grade, date)
SELECT e.id, 'NORMAL',
       CASE
           WHEN s.number IN ('V10-S01','V10-S02','V10-S03','V10-S04','V10-S05','V10-S06') THEN 18
           WHEN s.number IN ('V10-S07','V10-S08','V10-S09','V10-S10','V10-S11','V10-S12') THEN 18
           WHEN s.number IN ('V10-S13','V10-S14','V10-S15','V10-S16','V10-S17','V10-S18') THEN 17
           ELSE 13
           END,
       '2025-01-25'
FROM enrolment e
         JOIN student s ON s.id = e.student_id
WHERE s.number LIKE 'V10-S%';

-- 6. Autoevaluación solo para 2 alumnos en cold start (V10-S25 y V10-S26 quedan completamente sin datos -> level = null)
INSERT INTO self_assessment (student_id, area_code, level, assessed_at)
SELECT s.id, 'PROG', 65, '2026-11-20' FROM student s WHERE s.number = 'V10-S23'
UNION ALL
SELECT s.id, 'WEB', 70, '2026-11-20' FROM student s WHERE s.number = 'V10-S23'
UNION ALL
SELECT s.id, 'QUAL', 60, '2026-11-20' FROM student s WHERE s.number = 'V10-S24';

-- 7. Contexto de agrupación (adaptado exactamente al esquema V9) con 23 participantes (20 con perfil + 3 en cold start)
INSERT INTO grouping_context (name, description, course_unit_id, created_at)
SELECT
    'Software Quality Final Project (LEI)',
    'Balanced teams of 4-5 students covering full-stack, DB, QA and project management',
    cu.id,
    '2026-11-28 10:00:00.000000'
FROM course_unit cu
WHERE cu.code = 'QUAL1';

INSERT INTO grouping_participant (context_id, student_id)
SELECT gc.id, s.id
FROM grouping_context gc
         CROSS JOIN student s
WHERE gc.name = 'Software Quality Final Project (LEI)'
  AND s.number BETWEEN 'V10-S01' AND 'V10-S23';
