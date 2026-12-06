START TRANSACTION;
INSERT INTO libro (titulo) VALUES ('Prueba local');
SELECT id, titulo FROM libro WHERE titulo = 'Prueba local';
ROLLBACK;
