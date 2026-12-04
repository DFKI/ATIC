# Molecule

The Molecule endpoint returns a "molecule" of a resource — its RDF excerpt with all incoming and outgoing triples, serialized as JSON-LD.

## What is a Molecule?

In RDF, a resource is a node in a vast graph. When building user interfaces or sharing data, you usually want a complete, self-contained view of a single resource. A molecule provides that: it is the subgraph of triples centered on one resource, including nested resources and literals.

## Endpoint

The molecule endpoint is registered via `MoleculeEndpoint` and is accessible at `/molecule/{uri}`.

## Using the Molecule Endpoint

```bash
curl -H "Authorization: Bearer <TOKEN>" \
  "http://127.0.0.1:6583/molecule/http://example.org/alice"
```

The response is JSON-LD containing the resource and all its connected triples.

## When to Use Molecules

- Building user interfaces that display individual records
- Sharing data between systems as self-contained JSON documents
- Debugging RDF data at the resource level
- Replacing raw SPARQL results with structured JSON for web consumption
