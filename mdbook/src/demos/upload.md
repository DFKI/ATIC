# Upload

Import RDF data into ATIC from external sources. The upload endpoint supports various serialization formats.

## Endpoint

```bash
POST /upload
```

## Basic Upload

```bash
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  -F "file=@data.ttl" \
  http://127.0.0.1:6583/upload
```

## Upload into a Specific Graph

```bash
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  -F "file=@data.ttl" \
  -F "graph=https://example.org/graph/my-graph" \
  http://127.0.0.1:6583/upload
```

## Upload with Permission Grant

Grant read access to a group for all resources imported:

```bash
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  -F "file=@data.ttl" \
  -F "group=https://example.org/group/researchers" \
  -F "permission=READ" \
  http://127.0.0.1:6583/upload
```

## Custom Import Settings

Control buffer and batch sizes for performance tuning:

```bash
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  -F "file=@data.ttl" \
  -F "buffer-size=1000" \
  -F "batch-size=1000" \
  http://127.0.0.1:6583/upload
```

## Supported Formats

ATIC can import RDF data in standard serialization formats including:
- Turtle (`.ttl`)
- N-Triples (`.nt`)
- RDF/XML (`.rdf`, `.xml`)
- JSON-LD (`.jsonld`)
- N-Quads (`.nq`)

The Jena RDF parser handles the format detection automatically based on file content.

## What Happens After Upload

1. The RDF data is parsed and triples are inserted into the quadstore
2. RDF Patches are generated for each committed transaction
3. Permissions are applied as specified
4. The data is immediately available for querying via SPARQL
