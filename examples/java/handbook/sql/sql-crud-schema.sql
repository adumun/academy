CREATE DATABASE IF NOT EXISTS preparacion_db;
USE preparacion_db;

CREATE TABLE libro (
    id INT AUTO_INCREMENT PRIMARY KEY,
    titulo VARCHAR(120) NOT NULL
);

INSERT INTO libro (titulo)
VALUES ('Java esencial'), ('Bases de datos');
