---
title: "Contratos, responsabilidades y dependencias"
description: "Separación de responsabilidades, acoplamiento, invariantes y consumidores."
---

**Tipo:** explicación. **Nivel:** complementario.

## Responsabilidad y contrato

Los conceptos generales de [operaciones y contratos](/handbook/foundations/operations/) y [encapsulamiento](/handbook/foundations/objects/) son el punto de partida. Una responsabilidad no depende de un lenguaje ni de un tipo de almacenamiento.

Una responsabilidad es una obligación concreta de una parte del software. Una clase, módulo o servicio debe poseer responsabilidades claras. Un contrato describe qué operaciones ofrece, qué entradas admite, qué resultados produce y cómo comunica fallos. Un consumidor utiliza ese contrato; una implementación realiza el trabajo.

Por ejemplo, un servicio de cálculo ofrece convertir una unidad de medida. El consumidor no necesita conocer el algoritmo interno. Un resultado inexistente y un fallo al realizar la operación deben tener significados distintos.

## Invariantes y límites

Una invariante es una condición que debe conservarse para que un objeto o proceso permanezca válido. Una temperatura absoluta no puede ser menor que cero kelvin; el componente responsable debe proteger esa condición. Un límite de responsabilidad establece quién protege una regla y quién consume el resultado.

## Acoplamiento y cohesión

El acoplamiento describe cuánto depende una parte de detalles de otra; la cohesión, cuánto se relacionan las responsabilidades dentro de una parte. Depender de una [interfaz](/handbook/java/interfaces/) puede reducir el acoplamiento a una implementación. No elimina todas las dependencias: el consumidor sigue dependiendo de su semántica.

En MVC, la vista presenta datos, el controlador coordina la interacción y el modelo representa información y reglas. DAO concentra acceso a datos. No conviertas estas etiquetas en capas sin propósito ni dupliques las reglas de negocio por cada pantalla.

## Comprobación

Imagina sustituir el algoritmo de conversión de unidades por otro. Identifica qué código debería cambiar, qué contrato debe permanecer y qué casos deben verificarse. Si el cambio obliga a reescribir todos los consumidores, revisa el acoplamiento.

## Comprobación razonada

Para el modelo decimal ideal, K = °C + 273,15. Una implementación debe devolver 273,15 K para 0 °C y 0 K para −273,15 °C; debe rechazar −273,16 °C. Si utiliza valores aproximados, el contrato debe definir la tolerancia. Comparar dos implementaciones entre sí no basta: ambas podrían compartir un error.

## Aplicaciones e implementaciones

- [Interfaces Java](/handbook/java/interfaces/): contratos expresados en un lenguaje concreto.
- [MVC y DAO](/handbook/architecture/): aplicación al diseño de interfaces y persistencia.

## Visualizar dependencias

![Un consumidor usa el contrato de conversión; las implementaciones A y B cumplen ese contrato. El consumidor no depende directamente de sus detalles.](/diagrams/contract-dependencies.svg)

Una dependencia puede ser estructural (una parte necesita un tipo o módulo) o semántica (depende de su comportamiento). Acoplamiento bajo no significa ausencia de dependencias: significa evitar que detalles innecesarios de una parte obliguen a modificar otra. Cohesión alta significa que una pieza concentra responsabilidades que cambian por motivos relacionados.

## Ejemplo de contrato y sustitución

```text
Contrato ConversorTemperatura:
    recibe una temperatura en Celsius (número finito)
    devuelve su equivalente en Kelvin
    rechaza temperaturas inferiores a -273,15 °C
```

Dos implementaciones pueden calcular mediante una fórmula o delegar a una biblioteca, pero deben conservar unidad, reglas de entrada y política de errores. Si una retorna Fahrenheit y otra Kelvin, no cumplen el mismo contrato aunque tengan una firma idéntica. Prueba entradas normales, límite físico y valor inválido.

## Separar responsabilidades sin multiplicar capas

| Señal | Pregunta |
|---|---|
| Un cambio de formato obliga a editar reglas de negocio | ¿Se mezclaron representación y dominio? |
| Un componente contiene muchas operaciones no relacionadas | ¿Puede dividirse por razones reales de cambio? |
| Toda clase tiene una interfaz sin alternativas ni contrato útil | ¿Aporta aislamiento o solo agrega navegación? |
| Dos componentes validan la misma invariante de forma diferente | ¿Quién tiene la autoridad sobre esa regla? |

La validación de entrada puede comprobar formato y dar feedback temprano; el propietario de una invariante debe protegerla independientemente del consumidor. Las pruebas de un consumidor aislado no certifican la implementación sustituida.

## Conceptos relacionados

- [Interfaces y polimorfismo](/handbook/java/interfaces/)
- [Clases y objetos](/handbook/java/classes-and-objects/)
- [MVC y DAO](/handbook/architecture/)
- [Observer](/handbook/architecture/observer/)

## Referencias

- [Interfaces en Java](https://dev.java/learn/interfaces/)
