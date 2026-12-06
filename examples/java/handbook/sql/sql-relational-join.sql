CREATE TABLE categoria_demo (
    id INT PRIMARY KEY,
    nombre VARCHAR(80) NOT NULL
);
CREATE TABLE producto_demo (
    id INT PRIMARY KEY,
    nombre VARCHAR(80) NOT NULL,
    categoria_id INT NOT NULL,
    FOREIGN KEY (categoria_id) REFERENCES categoria_demo(id)
);
INSERT INTO categoria_demo VALUES (1, 'Audio');
INSERT INTO producto_demo VALUES (10, 'Parlante', 1), (11, 'Microfono', 1);
SELECT producto_demo.nombre, categoria_demo.nombre AS categoria
FROM producto_demo
JOIN categoria_demo ON producto_demo.categoria_id = categoria_demo.id
ORDER BY producto_demo.id;
