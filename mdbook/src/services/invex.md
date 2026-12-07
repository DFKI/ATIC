# Invex

The Invex endpoint provides index-free adjacency traversal for efficient navigation through your RDF graph.

## What is Invex?

In traditional RDF stores, finding all neighbors of a node typically requires scanning indices. Invex follows links directly from resource to resource — much like how a linked list works in computer science. This makes multi-hop traversals significantly faster.

## Endpoints

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/invex` | Traverse from a resource |
| `GET` | `/invex/health` | Health check for the Invex service |
| `POST` | `/invex/rebuild` | Rebuild the Invex index |

## Usage

```bash
curl -H "Authorization: Bearer <TOKEN>" \
  "http://127.0.0.1:6583/invex?uri=http://example.org/alice&depth=2"
```

Query parameters:
- `uri` — The starting resource URI (required)
- `depth` — Maximum number of hops (default: varies by implementation)
- `include` — Which direction: `outgoing`, `incoming`, or `both`

## Rebuilding the Index

After large data imports or schema changes, rebuild the Invex index:

```bash
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/invex/rebuild
```

## Health Check

Verify the Invex service is operational:

```bash
curl -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/invex/health
```

## Access Control

Invex respects ATIC's Discretionary Access Control model. You will only see triples and resources you have permission to access through your user context.
