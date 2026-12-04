# SPARQL

ATIC provides a SPARQL endpoint for querying and updating RDF data. It is built on Apache Jena's SPARQL processor (`jena-arq`).

## Endpoints

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/sparql` | Execute a SPARQL SELECT query |
| `POST` | `/sparql` | Execute a SPARQL SELECT query |
| `POST` | `/update` | Execute a SPARQL UPDATE request |

## Authentication

All SPARQL requests require a JWT bearer token:

```bash
-H "Authorization: Bearer <TOKEN>"
```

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
