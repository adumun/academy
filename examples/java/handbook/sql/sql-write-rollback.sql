START TRANSACTION;

SELECT id, titulo FROM libro WHERE id = 1;

UPDATE libro
SET titulo = 'Java actualizado'
WHERE id = 1;

SELECT ROW_COUNT() AS filas_afectadas;
SELECT id, titulo FROM libro WHERE id = 1;

ROLLBACK;
