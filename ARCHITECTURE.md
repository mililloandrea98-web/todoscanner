# Architettura e funzionalità

Panoramica tecnica del progetto **todo-scanner**, pensata per chi deve modificare o estendere
il codice. Per l'uso pratico dell'API (avvio, esempi di chiamata) vedi [README.md](README.md).

## Cosa fa

`todo-scanner` è un servizio web a scopo unico: riceve un percorso di filesystem, scansiona
ricorsivamente i file al suo interno cercando commenti `TODO`/`FIXME`, e restituisce i risultati
raggruppati per file tramite un endpoint REST. Non c'è persistenza: ogni chiamata esegue una
scansione sincrona e stateless del filesystem, il cui risultato non viene mai salvato.

## Stack

- Java 17, Spring Boot 3 (solo modulo Web), Maven
- Nessun database, nessuna cache, nessuno storage esterno

## Flusso di una richiesta

```
GET /api/todos?path=<dir>
        │
        ▼
TodoScanController          (web/)   — valida l'input HTTP, delega al service
        │
        ▼
TodoScannerService           (service/) — cammina l'albero di directory, applica il regex,
        │                                 raggruppa e ordina i risultati
        ▼
List<FileTodos>              (model/)  — ogni FileTodos contiene una List<TodoItem>
        │
        ▼
GlobalExceptionHandler       (web/)   — se il path non è una directory, converte
                                         IllegalArgumentException in una risposta 400 JSON
```

## Componenti principali

### `TodoScannerApplication` (radice del package)
Entry point Spring Boot standard (`@SpringBootApplication`). Avvia il server embedded
sulla porta configurata in [application.yml](src/main/resources/application.yml) (default `8080`).

### `web.TodoScanController`
Unico endpoint REST, `GET /api/todos`. Riceve il parametro di query `path`, lo converte in
`java.nio.file.Path` e delega interamente la logica a `TodoScannerService`. Non contiene
gestione errori propria: si affida a `GlobalExceptionHandler` per tradurre eccezioni di
validazione in risposte HTTP pulite.

### `web.GlobalExceptionHandler`
`@RestControllerAdvice` globale che intercetta `IllegalArgumentException` lanciata da
qualunque controller dell'applicazione e la trasforma in una risposta `400 Bad Request`
con corpo JSON `{"error": "<messaggio>"}`, invece del generico `500` che Spring
restituirebbe di default.

### `service.TodoScannerService`
Cuore della logica applicativa. È **stateless** e quindi sicuro da chiamare
concorrentemente da più thread — ogni invocazione di `scan(Path)` è indipendente.

Passi eseguiti da `scan(Path rootDir)`:
1. Verifica che `rootDir` sia effettivamente una directory; altrimenti lancia
   `IllegalArgumentException` (che il `GlobalExceptionHandler` intercetta).
2. Cammina ricorsivamente l'albero con `Files.walk`.
3. Scarta ogni percorso che passa attraverso una directory il cui nome è in
   `IGNORED_DIR_NAMES`: `.git`, `node_modules`, `target`, `build`, `.idea`, `.vscode`,
   `dist`, `out`.
4. Per ogni file regolare rimasto, legge il contenuto come testo riga per riga e applica
   il regex `TODO_PATTERN` (`\b(TODO|FIXME)\b[:\-]?\s*(.*)`), agnostico rispetto alla
   sintassi del commento (funziona con `//`, `#`, `<!-- -->`, ecc., perché cerca solo la
   parola chiave nuda sulla riga).
5. I file che non possono essere letti come testo (binari, encoding non supportato) vengono
   **saltati silenziosamente** — non fanno fallire l'intera scansione.
6. I file senza alcun match vengono omessi dal risultato (non compaiono come `FileTodos`
   con lista vuota).
7. I risultati finali sono ordinati alfabeticamente per percorso relativo alla radice
   scansionata, per garantire un output deterministico.

### `model.FileTodos` / `model.TodoItem`
Due Java `record` immutabili che modellano l'output:
- `FileTodos(filePath, items)`: un file e la lista ordinata (per numero di riga) dei suoi match.
- `TodoItem(tag, lineNumber, text)`: un singolo match, con la parola chiave (`TODO`/`FIXME`),
  il numero di riga (1-based) e il testo libero che segue il tag (già "trimmato").

## Gestione degli errori

L'unico caso di errore applicativo gestito esplicitamente è: **il percorso passato non è una
directory** (non esiste, è un file, permessi insufficienti che impediscono di riconoscerlo come
directory). In quel caso:
- `TodoScannerService.scan` lancia `IllegalArgumentException`.
- `GlobalExceptionHandler` la converte in `400 Bad Request` con body `{"error": "..."}`.

Altri errori di I/O durante il walk dell'albero (es. problemi di permessi a metà scansione)
propagano come `UncheckedIOException` e risultano quindi in un `500` standard di Spring, dato
che non esiste un handler dedicato per quel caso.

## Limiti noti / non-obiettivi

- Nessuna paginazione: una directory enorme viene scansionata per intero in una singola richiesta
  sincrona, senza timeout applicativo.
- Nessuna cache: due richieste identiche rieseguono lo scan da zero.
- Il regex individua solo le keyword `TODO`/`FIXME` in maiuscolo e come parola intera; varianti
  come `todo`, `to-do` o `@todo` non vengono riconosciute.
- Non distingue codice da commenti/stringhe: se la keyword compare in una stringa letterale o in
  testo non di commento, viene comunque conteggiata come match.

## Documentazione di riferimento

- API e istruzioni d'uso: [README.md](README.md)
- Javadoc generata: `mvn javadoc:javadoc` produce l'HTML in `target/site/apidocs/index.html`
- Commenti in-code: ogni classe e metodo pubblico/privato non banale ha Javadoc descrittiva
  di comportamento, parametri, valori di ritorno ed eccezioni
