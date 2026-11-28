CREATE DATABASE IF NOT EXISTS preparacion_db;

CREATE USER 'academy_lab'@'localhost'
IDENTIFIED BY 'REEMPLAZAR_CON_CONTRASENA_LOCAL';

GRANT SELECT, INSERT, UPDATE, DELETE
ON preparacion_db.*
TO 'academy_lab'@'localhost';

USE preparacion_db;

CREATE TABLE IF NOT EXISTS libro (
    id INT AUTO_INCREMENT PRIMARY KEY,
    titulo VARCHAR(120) NOT NULL
);
