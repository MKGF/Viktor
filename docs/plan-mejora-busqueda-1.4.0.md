# Plan de mejora de la búsqueda

## Objetivo

Mejorar la fuerza de juego de Viktor frente a motores más fuertes, refinando la búsqueda
iterativa y midiendo el efecto de cada cambio. Ganar partidas a Maia 1800 y Maia 1900 es una
referencia inicial, pero no basta para atribuir la mejora a un componente concreto ni para
estimar la fuerza del motor.

## Alcance de la versión 1.4.0

La versión incluye la instrumentación de búsqueda, la mejor jugada de la tabla de transposiciones
en nodos interiores, MVV-LVA activado por defecto y las herramientas de comparación de posiciones
y partidas. Estas mejoras ya están implementadas; queda validar y preparar la entrega de la versión.

Las investigaciones descritas a continuación, incluidas las comparaciones de fuerza, *killer
moves*, *history heuristic*, SEE, PVS y búsqueda selectiva, se posponen para después de la 1.4.0.
No son requisitos para cerrar esta versión.

## Situación de partida

- La búsqueda iterativa conserva la última iteración completada y utiliza su mejor jugada para
  ordenar la raíz de la siguiente iteración.
- Alfa-beta dispone de quiescence, ordenación táctica y una tabla de transposiciones compartida
  entre las iteraciones de una búsqueda.
- La tabla almacena puntuaciones, cotas y la mejor jugada. Solo reutiliza puntuaciones con la
  misma profundidad restante y distancia desde la raíz; usa la mejor jugada para ordenar primero
  los nodos interiores después de verificarla contra las jugadas legales de la posición actual.
  El hash incluye el contador de medias jugadas y una huella del historial relevante para la
  repetición.
- La ordenación prioriza promociones, capturas y jaques; clasifica las capturas con MVV-LVA,
  pero no aprende de cortes anteriores en jugadas tranquilas.
- La evaluación incluye material y criterios posicionales básicos. No evalúa explícitamente
  movilidad, estructura de peones ni ataques al rey.
- La gestión del tiempo ya utiliza límites suaves y señales de estabilidad en determinadas
  posiciones. Su efecto sobre la fuerza de juego aún debe medirse.

## Principios de trabajo

1. Introducir y medir cada técnica por separado frente a una versión base identificada.
2. Preservar la legalidad, las reglas de tablas, la distancia al mate y el resultado de la última
   iteración completada ante una cancelación.
3. Distinguir las optimizaciones que conservan la búsqueda completa de las técnicas selectivas
   que pueden cambiar el resultado y necesitan pruebas de fuerza adicionales.
4. No considerar una reducción de nodos, un aumento de profundidad o una victoria aislada como
   prueba suficiente de mejora de juego.

## Fases

### 1. Línea base e instrumentación

El benchmark existente informa de profundidad completada, nodos por iteración, nodos de
quiescence, consultas, aciertos y cortes de la tabla de transposiciones, usos de su mejor jugada,
almacenamientos y frecuencia de cortes con la primera jugada. Mide también tiempo y nodos por
segundo para detectar costes adicionales.

Complementar las mediciones con:

- [x] Un conjunto reproducible de posiciones tácticas, defensivas, estratégicas y de finales, con
  FEN y jugadas aceptables documentadas (`SearchPositionSuite`).
- [x] Partidas por parejas contra el comportamiento base 1.3.0, con la misma apertura y colores
  invertidos, profundidad fija igual y configuración conocida (`SearchMatchBenchmark`).
- Comparaciones adicionales contra oponentes externos, incluidas versiones más fuertes de Maia
  u otros motores, sin tratar una partida individual como evidencia concluyente.

Registrar versiones, opciones, apertura, configuración de libro y tablebases, hardware, control
de tiempo y resultados. Usar suficientes partidas para estimar la incertidumbre; si el resultado
no es concluyente, ampliar la muestra antes de aceptar o descartar una mejora.

El benchmark de partidas es determinista y por profundidad fija; el orden de jugadas se compara
aisladamente con el resto de opciones iguales y MVV-LVA desactivado en ambos lados.
`SearchMoveOrderingBenchmark` compara el orden de capturas anterior con MVV-LVA en las mismas
posiciones, registrando puntuación, nodos y tiempo. La
suite y el runner registran las posiciones, jugadas y configuración, pero los resultados de una
muestra corta son solo una comprobación funcional, no una estimación de fuerza.

### 2. Ordenación de jugadas

La mejor jugada guardada en la tabla ya se prueba primero en nodos interiores —también cuando la
entrada no tiene la profundidad adecuada para reutilizar su puntuación— y se comprueba su
legalidad antes de usarla.

Evaluar por separado:

- [x] Clasificación de capturas MVV-LVA activada por defecto y desactivable para compararla a
  profundidad fija mediante `SearchMoveOrderingBenchmark`.
- [ ] Seguir midiendo MVV-LVA con más posiciones y partidas; investigar SEE solo si deja
  capturas tácticamente mal ordenadas.
- *Killer moves* y *history heuristic* para priorizar jugadas tranquilas que han producido cortes.

En Windows 10 con JDK 24.0.2, una ejecución a profundidad 3 (2 calentamientos y 5 muestras)
conservó las puntuaciones y jugadas aceptables en las ocho posiciones. La suma de nodos medianos
por posición bajó de 7.569 a 6.656, principalmente por las dos posiciones de apertura; en una
posición táctica aumentó ligeramente. Esta medición precede a una corrección de la prioridad
entre víctimas de valor similar; los tiempos medianos fueron mixtos y no prueban una mejora de
fuerza. Se activó por defecto por decisión del usuario, pendiente de más mediciones.

Tras corregir la prioridad, otra ejecución en el mismo entorno a profundidad 4, con un
calentamiento y tres muestras, mantuvo puntuaciones y jugadas aceptables en las ocho posiciones.
La suma de nodos medianos bajó de 57.821 a 32.481; la mayor reducción se concentró en las dos
posiciones de apertura. Los tiempos medianos fueron mixtos y la muestra no estima la fuerza.

Comparar resultados a profundidad fija, nodos y tiempo, además de las partidas. La ordenación
puede cambiar la elección entre jugadas empatadas, pero no debería alterar la puntuación de una
búsqueda completa equivalente.

### 3. Aprovechamiento de la tabla de transposiciones

Medir aciertos, cortes, ocupación y colisiones antes de modificar la capacidad o la política de
reemplazo. Evaluar después si resulta beneficioso reutilizar entradas más profundas y cómo
normalizar las puntuaciones de mate.

Tratar las entradas de distinta profundidad como una decisión semántica que debe validarse,
no como una equivalencia automática con una búsqueda a profundidad fija. Mantener la seguridad
respecto al historial de repetición, al contador de medias jugadas y a las cotas alfa-beta.

### 4. Ventanas de aspiración y PVS

Una vez mejorada la ordenación, probar las técnicas por separado:

- **Ventanas de aspiración:** iniciar la siguiente iteración alrededor de la puntuación anterior
  y ampliar o repetir la búsqueda cuando el resultado quede fuera de la ventana.
- **Principal variation search (PVS):** buscar primero la jugada mejor ordenada y utilizar
  ventanas más estrechas para las restantes, con la correspondiente búsqueda completa cuando
  sea necesaria.

Comprobar las cotas, las repeticiones de búsqueda, las puntuaciones de mate y la recuperación de
la última iteración completada si se agota el tiempo durante una repetición.

### 5. Búsqueda selectiva

Tras estabilizar las fases anteriores, experimentar con reducciones de movimientos tardíos
(*late move reductions*) y, posteriormente, con *null-move pruning*. Estas técnicas pueden
reducir trabajo, pero también ocultar tácticas o fallar en posiciones de zugzwang.

Definir sus condiciones y excepciones de forma conservadora, incluir pruebas específicas y
comparar su fuerza mediante partidas. Mantener la posibilidad de desactivarlas durante los
experimentos para facilitar comparaciones y detectar regresiones.

### 6. Gestión del tiempo y evaluación

Medir si los límites suaves y las señales de estabilidad detienen búsquedas que habrían mejorado
la decisión, y ajustar la política en función de partidas con distintos controles de tiempo.
Conservar el límite duro y el resultado de la última iteración completada.

Analizar derrotas y posiciones problemáticas para separar fallos tácticos atribuibles a la
búsqueda de errores posicionales. Si predominan estos últimos, investigar mejoras de evaluación
como movilidad, estructura de peones y seguridad del rey. Más profundidad no garantiza por sí
sola la corrección de una evaluación deficiente.

## Primer incremento recomendado

La instrumentación, la jugada de transposición en nodos interiores, la suite reproducible, el
runner de partidas por parejas y el experimento MVV-LVA ya están implementados. Aceptar cada
incremento según su corrección, su coste y los resultados de la comparación, no únicamente por
alcanzar una profundidad mayor.
