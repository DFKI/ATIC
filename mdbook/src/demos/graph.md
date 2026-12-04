# Graph

The Graph demo showcases ATIC's graph management capabilities: creating, listing, deleting, and sharing RDF graphs.

## Endpoints

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/graph` | List graphs accessible to the current user |
| `POST` | `/graph` | Create a new graph |
| `DELETE` | `/graph/{uri}` | Delete a graph |

## Listing Graphs

```bash
curl -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/graph
```

Add query parameters for more detail:

```bash
# Include triples in response
curl -H "Authorization: Bearer <TOKEN>" \
  "http://127.0.0.1:6583/graph?triples"

# Include permissions in response
curl -H "Authorization: Bearer <TOKEN>" \
  "http://127.0.0.1:6583/graph?permissions"
```

## Creating a Graph

```bash
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/graph
```

Or specify a graph URI:

```bash
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  http://127.0.0.1:6583/graph \
  -d '{"graph":"https://example.org/graph/my-graph"}'
```

## Deleting a Graph

```bash
curl -X DELETE \
  -H "Authorization: Bearer <TOKEN>" \
  "http://127.0.0.1:6583/graph/https%3A%2F%2Fexample.org%2Fgraph%2Fmy-graph"
```

## Sharing Graphs

See the [Users](../administration/users.md) page for graph sharing examples.

## Access Control

The `/graph` endpoint only returns graphs you have access to (READ permission or higher). You can only delete a graph you have ADMIN permission for.
