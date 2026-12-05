# SPARQL

ATIC provides a SPARQL endpoint for querying and updating RDF data. It is built on Apache Jena's SPARQL processor (`jena-arq`).

## Endpoints

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/sparql` | Execute a SPARQL SELECT/ASK/CONSTRUCT query |
| `POST` | `/sparql` | Execute a SPARQL SELECT/ASK/CONSTRUCT query |
| `POST` | `/sparql:abort` | Cancel a running query |
| `POST` | `/update` | Execute a SPARQL UPDATE request |

## Authentication

All SPARQL requests require a JWT bearer token:

```bash
-H "Authorization: Bearer <TOKEN>"
```

## Query Timeout

SPARQL queries are subject to a configurable timeout (default: 30 seconds). You can override it per request:

```bash
-H "Atic-Timeout: 60"
```

| HTTP Status | Meaning |
|-------------|---------|
| `408 Request Timeout` | Query exceeded the timeout |
| `409 Conflict` | Query was explicitly aborted via `/sparql:abort` |

Query responses include a custom header with the query ID:

```bash
-H "Atic-Query-Id: <UUID>"
```

This ID can be used to abort the query before it completes.

## Executing Queries

### GET with query parameter

```bash
curl --get \
  -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/sparql \
  --data-urlencode "query=SELECT * WHERE { ?s ?p ?o } LIMIT 10"
```

### POST with body

```bash
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/sparql \
  --data 'SELECT * WHERE { ?s ?p ?o } LIMIT 10'
```

### Abort a running query

```bash
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/sparql:abort \
  --data "queryId=<QUERY_ID>"
```

### SPARQL Update

```bash
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/update \
  --data 'INSERT DATA { GRAPH <https://example.org/g> { <a> <b> <c> } }'
```

## Access Control

ATIC's Discretionary Access Control (DAC) is enforced on every query. You can only read graphs and resources you have permission to access.

Permission levels:
- **READ (1)** — can view triples
- **REFER (2)** — can reference resources (e.g., use ontology classes) without modifying them
- **EDIT (3)** — can add and remove triples
- **ADMIN (4)** — full control, including graph deletion

## The Web Interface

The SPARQL interface is accessible through the ATIC web application. Navigate to the SPARQL demo from the home page to access the graphical query interface.

### Features

- **ACE editor** with SPARQL syntax highlighting (IRIs, CURIEs, prefix keywords, functions)
- **Multiple query tabs** — run and compare queries independently
- **Per-query execution state** — each query tracks its own running status, timing, and results
- **Query cancellation** — Cancel button appears after 3 seconds of execution; abort via `/sparql:abort`
- **Result set protection** — tables are limited to 1,000 rows; raw JSON responses are truncated to ~1 MB to prevent browser freeze
- **Execution timing** — start time, end time, and duration displayed with status color (green = success, red = error)
- **Persistent state** — queries, prefixes, and endpoint selections are saved to `localStorage` and restored on reload
