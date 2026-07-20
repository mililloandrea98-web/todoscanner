# todo-scanner

Scansiona una directory alla ricerca di commenti `TODO` e `FIXME`, e li restituisce
raggruppati per file (ordinati alfabeticamente per percorso), con numero di riga e testo.

## Stack

- Java 17
- Spring Boot 3 (Web)
- Maven

## Avvio

```powershell
mvn spring-boot:run
```

L'app parte sulla porta `8080`.

## Utilizzo

```
GET /api/todos?path=<percorso-assoluto-da-scansionare>
```

Esempio:

```powershell
curl "http://localhost:8080/api/todos?path=C:/progetti/mio-repo"
```

Risposta di esempio:

```json
[
  {
    "filePath": "src/main/java/App.java",
    "items": [
      { "tag": "TODO", "lineNumber": 12, "text": "gestire il caso null" }
    ]
  },
  {
    "filePath": "src/main/java/Utils.java",
    "items": [
      { "tag": "FIXME", "lineNumber": 4, "text": "bug su edge case" }
    ]
  }
]
```

## Note

- Directory ignorate di default: `.git`, `node_modules`, `target`, `build`, `.idea`, `.vscode`, `dist`, `out`.
- I file non leggibili come testo (es. binari) vengono saltati silenziosamente.

## Test

```powershell
mvn test
```

## Documentazione

- [ARCHITECTURE.md](ARCHITECTURE.md): panoramica dell'architettura, flusso delle richieste e
  dettagli della logica di scansione.
- Javadoc: `mvn javadoc:javadoc` genera l'HTML in `target/site/apidocs/index.html`.
