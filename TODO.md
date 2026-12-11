# TODO - Motor de ajedrez

Hoja de ruta del proyecto. El motor ya dispone de búsqueda, evaluación posicional básica y una
integración UCI.

## 1. Base del dominio

- [x] Definir un `Board` que represente el estado completo del tablero.
- [x] Rehacer `Move` para incluir origen, destino, pieza, captura, promoción, enroque y en passant.
- [x] Convertir `Cell` en un valor inmutable con `equals`, `hashCode` y validación de coordenadas.
- [x] Completar `Piece` con color y posición.
- [x] Mantener `Move` como objeto de valor y delegar la decisión de tipos de jugada a `MoveGenerator`.

## 2. Reglas básicas

- [x] Implementar movimiento legal de peones.
- [x] Implementar movimiento legal de caballos.
- [x] Implementar movimiento legal de alfiles, torres y dama.
- [x] Implementar movimiento legal del rey.
- [x] Implementar capturas.
- [x] Implementar enroque.
- [x] Implementar en passant.
- [x] Implementar promoción de peón.
- [x] Hacer que `MoveGenerator` construya los tipos especiales de movimiento.

## 3. Estado de partida

- [x] Inicializar la posición estándar de ajedrez.
- [x] Guardar turno actual.
- [x] Guardar derechos de enroque.
- [x] Guardar posibilidad de en passant.
- [x] Guardar contador de medio-movimientos y número de jugada si hace falta.

## 4. Legalidad de jugadas

- [x] Generar movimientos pseudo-legales.
- [x] Filtrar movimientos que dejen al rey en jaque.
- [x] Detectar jaque.
- [x] Detectar jaque mate.
- [x] Detectar ahogado.
- [x] Detectar posiciones muertas por material en los casos reconocidos: reyes solos, un alfil
  o caballo contra un rey, o solo alfiles en casillas del mismo color.
- [ ] Ampliar la detección de posiciones muertas más allá de esos casos de material.
- [x] Implementar la reclamación de tablas por 50 jugadas y las tablas automáticas por 75 jugadas,
  incluida la prioridad del mate y la reclamación con una jugada anunciada.
- [x] Detectar la triple repetición y terminar la partida automáticamente por decisión de diseño.
- [ ] Si se adoptan las reglas oficiales de repetición, permitir reclamar por triple repetición
  e implementar las tablas automáticas por quíntuple repetición.

## 5. Aplicación y deshacer

- [x] Implementar `makeMove`.
- [x] Implementar `undoMove`.
- [x] Asegurar que una jugada aplicada y deshecha restaura exactamente el estado anterior.

## 6. Motor de búsqueda

### Fundamentos

- [x] Implementar evaluación material básica en centipeones.
- [x] Evaluar mate y ahogado desde la perspectiva indicada.
- [x] Definir la API de búsqueda y su resultado: mejor jugada, puntuación, profundidad y nodos.

### Búsqueda y calidad de jugada

- [x] Implementar minimax a profundidad fija.
- [x] Puntuar la distancia al mate para preferir mates rápidos y retrasar derrotas inevitables.
- [x] Añadir alpha-beta pruning.
- [x] Añadir ordenación de movimientos: promociones, capturas, jaques y mejor jugada anterior.
  `AlphaBetaSearch` acepta opcionalmente la clave de una jugada anterior en la raíz;
  el llamador puede proporcionarla a partir de una búsqueda previa.
- [x] Guardar la mejor jugada en la tabla de transposiciones y probarla primero en nodos
  interiores, verificando que sigue siendo legal en la posición actual.
- [x] Activar MVV-LVA por defecto para ordenar capturas. Puede desactivarse en `AlphaBetaSearch`
  para comparaciones. La primera muestra tuvo tiempos mixtos y no demuestra mejora de fuerza.
- [x] Añadir métricas de búsqueda por iteración y un conjunto reproducible de posiciones para
  comparar la búsqueda experimental con el comportamiento base 1.3.0.
- [x] Añadir un runner de partidas por parejas con la misma apertura, colores invertidos y
  configuración de profundidad fija.
- [x] Añadir iterative deepening para profundizar por etapas y respetar un límite de tiempo.
  `IterativeDeepeningSearch.findBestMove(board, limits, timeLimit)` devuelve la última iteración
  completada, reutilizando su mejor jugada en la siguiente. Si no se completa ninguna, lanza
  `SearchTimeoutException`. Los nodos incluyen el trabajo de la iteración interrumpida.
  El límite se comprueba entre operaciones de búsqueda, no interrumpe una operación en curso.
- [x] Añadir quiescence search en las hojas para resolver capturas, promociones y jaques pendientes.
  Se exploran capturas y promociones; si el rey está en jaque, se exploran todas las respuestas
  legales. La extensión se limita a ocho medias jugadas y entonces se evalúa incluso en jaque.
  Está activada por defecto en alpha-beta y búsqueda iterativa; puede desactivarse con el
  constructor que recibe `false`.
- [x] Añadir evaluación posicional gradual con tablas pieza-casilla, desarrollo de piezas
  menores y seguridad del rey mediante su ubicación y escudo de peones. La fase depende del
  material no peón y ajusta gradualmente la importancia del desarrollo, el refugio y la
  centralización del rey. No evalúa explícitamente movilidad, estructura de peones ni ataques
  al rey.
- [x] Añadir pruebas de evaluación y selección de jugadas en aperturas y finales para ambos
  colores, conservando las pruebas tácticas y aceptando varias jugadas razonables.
- [x] Incorporar un libro de aperturas Polyglot externo y opcional antes de la búsqueda, con
  validación de jugadas, selección ponderada y búsqueda normal cuando no hay una entrada válida.
  Su configuración en consola y UCI se explica en `README.md`.
- [x] Consultar opcionalmente bases Syzygy locales de tres y cuatro piezas en posiciones
  compatibles con las reglas de tablas; las limitaciones y configuración están en `README.md`.
- [ ] Ampliar la consulta de Syzygy a más posiciones sin comprometer las reclamaciones de tablas
  ni la repetición, y valorar la cobertura de cinco o más piezas.

## 7. Rendimiento (etapa inicial completada)

- [x] Medir tiempos de generación y búsqueda, profundidad alcanzada y nodos por segundo.
  `com.desierto.benchmark.SearchBenchmark` mide las posiciones inicial, táctica y final, con y
  sin quiescence ni tabla de transposiciones, en todas las combinaciones, a profundidad fija
  y con límite de tiempo. Ejecutar:
  `mvn compile` y luego `java -cp target\classes com.desierto.benchmark.SearchBenchmark`.
  Opcionalmente acepta cinco argumentos: calentamientos, muestras, profundidad fija,
  profundidad máxima iterativa y límite en milisegundos (por defecto `2 5 2 8 250`).
  Se muestran cada muestra y las medianas de tiempo y nodos por segundo, además de la versión
  de Java y datos del equipo. Las muestras que agotan el tiempo antes de completar una etapa
  se señalan como `timeout`; los nodos de una búsqueda iterativa incluyen la etapa interrumpida.
  También informa por iteración de nodos, nodos de quiescence, consultas/aciertos/cortes de la
  tabla, usos de su mejor jugada y cortes alfa-beta con la primera jugada. Las mediciones dependen
  de la máquina y no son umbrales de test.

- [x] Perfilar generación y búsqueda y optimizar la detección de ataques sin construir listas
  de piezas para cada comprobación. En Windows, JDK 24.0.2, AMD Family 23 Model 113 y con
  `SearchBenchmark 2 5 2 8 250`, la mediana táctica a profundidad 2 con quiescence y tabla
  pasó de 9,223 a 5,848 ms, y la búsqueda iterativa táctica de 31.513 a 47.694 nodos/s.
  Las 60 muestras a profundidad fija mantuvieron movimiento, puntuación, profundidad y nodos.
  El perfil JFR separado (3 calentamientos, 8 muestras y 400 ms) señaló `Board.getPieces`
  como primer método del proyecto en el 52 % de 3.926 muestras de ejecución, frecuentemente
  durante comprobaciones de jaque. Es un perfil estadístico de varias posiciones y modos,
  no una medición exacta de CPU; el JIT, la carga del equipo y el orden influyen en las cifras.

- [x] Añadir transposition table con hashing Zobrist para reutilizar posiciones repetidas.
  La tabla tiene 65536 entradas y pertenece a una búsqueda, incluidas sus iteraciones. El hash
  cubre piezas, color, posición, indicador de movimiento, turno, enroque, casilla en passant y
  contador de medio-movimientos y una huella del historial de repetición.
  Solo se reutilizan puntuaciones a la misma profundidad restante y distancia desde la raíz;
  las cotas alpha-beta se aplican según su tipo. Quiescence no se almacena en la tabla.
  Se activa por defecto y puede desactivarse con el segundo parámetro booleano de los
  constructores de `AlphaBetaSearch` e `IterativeDeepeningSearch`.
  La huella incluye el recuento de las posiciones relevantes desde el último movimiento de
  peón o captura, por lo que las transposiciones con contextos diferentes no comparten
  puntuaciones.

- [x] Evitar listas intermedias al obtener las piezas de un color.

### Mejoras de exploración realizadas

- [x] Sustituir las copias completas de `Board` por `make/unmake` interno con un `UndoState`.
  La búsqueda trabaja sobre una copia aislada de la posición inicial y revierte cada jugada
  incluso si se interrumpe por una excepción o por el límite de tiempo.
- [x] Reutilizar `make/unmake` al filtrar movimientos que dejan al rey en jaque.
  `Board` es mutable y no es seguro para acceso concurrente; también debe sincronizarse durante
  la generación de jugadas y la comprobación temporal de jaques.

### Posibles mejoras futuras (no bloqueantes)

- Optimizar estructuras de datos si se necesita más rendimiento y las mediciones identifican
  un cuello de botella.
- Evaluar una representación de tablero más compacta si se necesita más rendimiento y las
  mediciones justifican el cambio.

## 8. Interfaz y uso

- [x] Crear entrada por consola para jugar contra Viktor.
- [x] Mostrar tablero en texto.
- [x] Leer movimientos por coordenadas, incluidas las promociones. El uso se explica en `README.md`.
- [x] Aplicar en consola un límite de tiempo por jugada configurable mediante búsqueda iterativa.
- [x] Añadir integración UCI básica para GUIs, con posiciones FEN, historial de jugadas,
  búsqueda interrumpible, profundidad y control de tiempo.
- [x] Crear un ejecutable UCI autocontenido para Windows con `build-uci.ps1`.
- [x] Informar del resultado y contexto de cada búsqueda en consola y mediante diagnósticos UCI.
- [x] Guardar un registro legible por proceso UCI en la carpeta de usuario, con posiciones,
  iteraciones y decisiones, independientemente de los registros de la interfaz gráfica.
- [ ] Ampliar UCI con opciones adicionales si se necesitan: ponderación, `searchmoves` y
  límites de nodos, entre otras.

## 9. Tests

- [x] Test de posición inicial.
- [x] Test de movimientos de cada pieza.
- [x] Test de capturas.
- [x] Test de enroque.
- [x] Test de en passant.
- [x] Test de promoción.
- [x] Test de jaque, mate y ahogado.
- [x] Test de `makeMove` / `undoMove`.
- [x] Test de turno, legalidad y protección frente a metadatos de movimiento incorrectos.
- [x] Test de evaluación material, mate y ahogado.
- [x] Test de selección táctica del buscador: ganancia de material, defensa y mate.
- [x] Test de rendimiento y número de nodos al añadir optimizaciones.

## Próximos pasos

La estrategia propuesta para refinar la búsqueda iterativa y medir sus mejoras se describe en
[Plan de mejora de la búsqueda](docs/plan-mejora-busqueda-1.4.0.md).

1. Validar y preparar la entrega de la 1.4.0 con las mejoras ya implementadas: instrumentación,
   ordenación por jugada de transposición y MVV-LVA, y herramientas de comparación.
2. Después de la 1.4.0, ampliar las comparaciones y evaluar *killer moves* e *history heuristic*
   por separado, junto con las demás investigaciones del plan.

Las mejoras de reglas, rendimiento y UCI pendientes anteriores siguen siendo opcionales y se
abordarán cuando sean necesarias.
