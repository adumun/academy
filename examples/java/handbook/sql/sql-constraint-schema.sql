CREATE TABLE nivel_demo (
    id INT PRIMARY KEY,
    etiqueta VARCHAR(30) NOT NULL UNIQUE,
    valor INT NOT NULL CHECK (valor BETWEEN 0 AND 100)
);
INSERT INTO nivel_demo VALUES (1, 'A', 30);
