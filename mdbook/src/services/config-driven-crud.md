# Config-Driven CRUD Endpoints

Config-Driven CRUD Endpoints provide a YAML-based configuration system that automatically generates REST API endpoints for CRUD operations on RDF data. Each configuration file defines a set of endpoints with SPARQL queries for reading and writing.

## How It Works

CDCE reads YAML configuration files from two locations:

1. **Resources directory** — `src/main/resources/de/dfki/sds/aticserver/cdce/` (bundled at build time)
2. **Data directory** — the `cdce/` folder inside ATIC's data directory (for hot-reloadable config)

Each YAML file defines a `path` and a set of `endpoints`. On startup (and when the data directory config changes), the `ConfigDrivenCrudEndpoints` class registers Javalin HTTP routes for each endpoint type.

## Configuration File Structure

A YAML configuration file has this structure:

```yaml
path: /api/myservice

endpoints:
  get:
    sparql: |
      # SPARQL CONSTRUCT query for listing
    defaultLimit: 50
    defaultPageSize: 20
    frame: |
      # JSON-LD Framing template (optional)

  getInstance:
    sparql: |
      # SPARQL CONSTRUCT query for single resource
    frame: |
      # JSON-LD Framing template (optional)

  post:
    sparql: |
      # SPARQL INSERT update query

  putInstance:
    sparql: |
      # SPARQL INSERT update query (replaces resource)

  deleteInstance:
    sparql: |
      # SPARQL DELETE update query
```

## Configuration Keys

| Key | Type | Required | Description |
|-----|------|----------|-------------|
| `path` | string | Yes (top-level) | URL path prefix for all endpoints under this config |
| `endpoints` | object | Yes (top-level) | Map of endpoint type to configuration |
| `sparql` | string | Yes (per endpoint) | SPARQL query or update to execute |
| `defaultLimit` | integer | No | Default page size (default: 50) |
| `defaultPageSize` | integer | No | Default page size for page-based pagination (default: `defaultLimit`) |
| `frame` | string | No | JSON-LD Framing template to post-process JSON-LD output |

## Endpoint Types

### `get` — List Resources

**HTTP Method**: `GET <path>`

Executes a SPARQL CONSTRUCT query and returns the result as JSON-LD. Supports:

- `?limit` — Max number of results (injected by the system)
- `?offset` — Result offset (injected by the system)
- `page` — Page number for page-based pagination
- `page-size` — Page size for page-based pagination
- `graph` — Named graph to query (default: default graph)

If a `frame` is specified, the JSON-LD result is post-processed through JSON-LD Framing.

### `getInstance` — Get Single Resource

**HTTP Method**: `GET <path>/{uri}`

Same as `get`, but with the `?uri` variable pre-bound to the path parameter. Useful for fetching a specific resource.

### `post` — Create Resource

**HTTP Method**: `POST <path>`

Reads JSON-LD from the request body, materializes it into a temporary graph, and executes the SPARQL INSERT update.

The update query can reference the payload via the `?payload` variable (bound to a temporary graph URI) and use a `?meta` graph for metadata:

```yaml
post:
  sparql: |
    PREFIX foaf: <http://xmlns.com/foaf/0.1/>
    PREFIX atic: <urn:atic:>
    INSERT {
      ?newPerson a foaf:Person ;
                 foaf:name ?name .
      GRAPH ?meta {
        ?newPerson a atic:Location .
      }
    } WHERE {
      GRAPH ?payload {
        ?person a foaf:Person ;
              foaf:name ?name .
      }
      BIND( fn:createURN() AS ?newPerson )
    }
```

**Response**:
- `204 No Content` with `Location` header when a single resource is created
- `201 Created` with a JSON body listing all created resource URIs when multiple are created

The `atic:Location` marker in the `?meta` graph tells the server which resources to track for the `Location` header.

### `putInstance` — Replace Resource

**HTTP Method**: `PUT <path>/{uri}`

Reads JSON-LD from the body, then:

1. Loads the current state of the resource via `getInstance`
2. Materializes the new data via the SPARQL update
3. Computes the diff between old and new
4. Applies only the changes (delete old triples, insert new ones)

This ensures a true replace semantics — the resource ends up exactly as specified in the request body.

### `deleteInstance` — Delete Resource

**HTTP Method**: `DELETE <path>/{uri}`

Executes a SPARQL DELETE update with `?uri` bound to the path parameter. A common pattern:

```yaml
deleteInstance:
  sparql: |
    PREFIX foaf: <http://xmlns.com/foaf/0.1/>
    DELETE {
      ?uri ?p ?o .
      ?s ?p2 ?uri .
    } WHERE {
      {
        ?uri ?p ?o .
      }
      UNION
      {
        ?s ?p2 ?uri .
      }
    }
```

The `UNION` pattern deletes both outgoing and incoming triples for the resource.

## SPARQL Variable Bindings

| Variable | Source |
|----------|--------|
| `?uri` | Path parameter in `getInstance` and `putInstance` |
| `?limit` | Injected from `?limit` query param or default |
| `?offset` | Injected from `?offset` query param or default |
| `?page` | `page` query param (converted to offset/limit) |
| `?payload` | Temporary graph containing the request body for POST/PUT |
| `?meta` | Temporary graph for metadata markers (POST) |

## Pagination

CDCE supports both offset/limit and page/page-size pagination:

```bash
# Offset-based
GET /api/person?offset=20&limit=10

# Page-based
GET /api/person?page=3&page-size=15
```

## JSON-LD Framing

Use the `frame` key to apply JSON-LD Framing to your query results. This is useful for restructuring flat CONSTRUCT results into nested resource representations:

```yaml
get:
  sparql: |
    PREFIX foaf: <http://xmlns.com/foaf/0.1/>
    CONSTRUCT {
      ?person a foaf:Person ;
              foaf:name ?name ;
              foaf:mbox ?mbox .
    } WHERE {
      ?person a foaf:Person ;
              foaf:name ?name .
      OPTIONAL { ?person foaf:mbox ?mbox }
    }
  frame: |
    {
      "@context": {
        "foaf": "http://xmlns.com/foaf/0.1/",
        "name": "foaf:name",
        "mbox": { "@id": "foaf:mbox", "@type": "xsd:anyURI" }
      },
      "@type": "foaf:Person",
      "name": {},
      "mbox": {},
      "@id": {}
    }
```

## Example Configuration

See the person example for a complete working configuration:

- `atic-server/src/test/resources/de/dfki/sds/aticserver/cdce/person.yml`

This example configures CRUD endpoints for `foaf:Person` resources with listing, single-resource lookup, creation, replacement, and deletion — each with a dedicated SPARQL query.

## Access Control

All CDCE operations respect ATIC's discretionary access control (DAC) model. Write operations that violate permissions will be rejected with a `403 Forbidden` response.
