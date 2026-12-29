-- Dados de exemplo só para o teste no emulador: enche o app com 12 semanas de treino,
-- para as telas de histórico, estatísticas, recordes, corpo e Trainer aparecerem com conteúdo.
PRAGMA foreign_keys = ON;
DELETE FROM workouts;
DELETE FROM routines;
DELETE FROM body_logs;

INSERT INTO routines(id, name, notes) VALUES
  (901, 'Superior', 'Peito, costas, ombros e braços'),
  (902, 'Inferior', 'Quadríceps, posterior e abdômen');

CREATE TEMP TABLE ficha(rotina, ordem, nome, carga, degrau, reps);
INSERT INTO ficha VALUES
  (901, 0, 'Supino reto (barra)', 60, 2.5, 8),
  (901, 1, 'Supino inclinado (halteres)', 22, 1, 10),
  (901, 2, 'Crucifixo (halteres)', 12, 0.5, 12),
  (902, 0, 'Agachamento livre', 80, 2.5, 8),
  (902, 1, 'Leg press 45°', 160, 5, 12);
CREATE TEMP TABLE plano AS
  SELECT f.*, e.id AS ex FROM ficha f JOIN exercises e ON e.name = f.nome;

INSERT INTO routine_exercises(routineId, exerciseId, position, targetSets, warmupSets, repRange, warmupRange)
  SELECT rotina, ex, ordem, 3, CASE ordem WHEN 0 THEN 1 ELSE 0 END, reps || '-' || (reps + 2), '' FROM plano;

-- um treino a cada 2 dias, terminando ontem
WITH RECURSIVE n(i) AS (SELECT 0 UNION ALL SELECT i + 1 FROM n WHERE i < 39)
INSERT INTO workouts(id, title, startTime, endTime, notes, routineId)
  SELECT 9000 + i, CASE i % 2 WHEN 0 THEN 'Superior' ELSE 'Inferior' END,
    (strftime('%s', 'now', '-1 day') - (39 - i) * 172800) * 1000,
    (strftime('%s', 'now', '-1 day') - (39 - i) * 172800 + 3000 + (i * 37 % 13) * 60) * 1000,
    '', 901 + i % 2 FROM n;

-- a carga sobe um degrau a cada 3 treinos da mesma rotina; o crucifixo para de subir (fica estagnado)
INSERT INTO workout_sets(workoutId, exerciseId, exerciseOrder, setIndex, weightKg, reps, isWarmup, done, setType, targetReps)
  SELECT w.id, p.ex, p.ordem, s.k, p.carga + p.degrau * (CASE p.nome WHEN 'Crucifixo (halteres)' THEN MIN((w.id - 9000) / 6, 2) ELSE (w.id - 9000) / 6 END),
    p.reps + CASE WHEN s.k = 0 THEN 1 ELSE 0 END, 0, 1, 'normal', ''
  FROM workouts w JOIN plano p ON p.rotina = w.routineId
  JOIN (SELECT 0 AS k UNION SELECT 1 UNION SELECT 2) s WHERE w.id >= 9000;

-- treino em andamento, com recorde na segunda série
INSERT INTO workouts(id, title, startTime, endTime, notes, routineId)
  VALUES (9900, 'Superior', (strftime('%s', 'now') - 1458) * 1000, NULL, '', 901);
INSERT INTO workout_sets(workoutId, exerciseId, exerciseOrder, setIndex, weightKg, reps, isWarmup, done, setType, targetReps)
  SELECT 9900, ex, ordem, 0, 40, 10, 1, 1, 'warmup', '' FROM plano WHERE rotina = 901 AND ordem = 0
  UNION ALL
  SELECT 9900, ex, ordem, s.k, p.carga + p.degrau * 7, p.reps, 0, CASE WHEN ordem = 0 AND s.k < 3 THEN 1 ELSE 0 END, 'normal', ''
  FROM plano p JOIN (SELECT 1 AS k UNION SELECT 2 UNION SELECT 3) s WHERE rotina = 901;

WITH RECURSIVE n(i) AS (SELECT 0 UNION ALL SELECT i + 1 FROM n WHERE i < 9)
INSERT INTO body_logs(date, weightKg, bodyFat, waist, chest, arm, thigh, hip, notes)
  SELECT (strftime('%s', 'now') - (9 - i) * 1209600) * 1000, 81.6 - i * 0.4 + (i % 3) * 0.2, 18.5 - i * 0.3, 86 - i * 0.5, NULL, NULL, NULL, NULL, '' FROM n;
