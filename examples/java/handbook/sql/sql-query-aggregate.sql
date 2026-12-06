SELECT l.id, l.titulo, COUNT(p.id) AS cantidad
FROM libro AS l
LEFT JOIN prestamo AS p
    ON p.libro_id = l.id
GROUP BY l.id, l.titulo
ORDER BY cantidad DESC, l.id;
