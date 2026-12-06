CREATE TABLE prestamo (
    id INT AUTO_INCREMENT PRIMARY KEY,
    libro_id INT NOT NULL,
    fecha DATE NOT NULL,
    FOREIGN KEY (libro_id) REFERENCES libro(id)
);

SELECT l.id, l.titulo, p.fecha
FROM libro AS l
INNER JOIN prestamo AS p
    ON p.libro_id = l.id
ORDER BY l.id, p.id;
