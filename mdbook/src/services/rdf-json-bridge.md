# RDF-JSON Bridge

The **RDF-JSON Bridge** (also called the JSON Bridge or RdfJsonBridge) provides a flexible JSON-template-based API for querying and mutating RDF data in ATIC. All query logic is specified inline in the request body as a JSON template.

## Overview

The Bridge is accessible at the `/bridge` endpoint and supports all HTTP methods: `GET`, `QUERY`, `POST`, `PUT`, `PATCH`, and `DELETE`. A web interface is available at `/bridge` (when accessed with `Accept: text/html`).

### How It Works

Every request carries a JSON template that describes what SPARQL query to build and how to shape the output. For write operations, the request body contains both the template and the data to write. The Bridge:

1. Parses the template to extract prefixes, WHERE patterns, OPTIONAL blocks, and mapping rules
2. Resolves variable bindings from `?key=value` query parameters and `$default` bindings
3. Builds and executes SPARQL queries against the RDF dataset
4. Maps result sets to JSON objects according to the `$map` definition

## Web Interface

Navigate to `/bridge` to access the interactive Bridge web interface. It provides:

- **Multiple tabs** — run several queries in parallel, rename by double-clicking
- **Method selector** — choose between QUERY, POST, PUT, PATCH, DELETE
- **Dry Run toggle** — preview the RDF patch without applying changes
- **Query parameters** — add key-value pairs as template bindings
- **Result tabs** — JSON response, RDF-Patch preview (write ops), and errors
- **State persistence** — queries are saved to localStorage

## Request Formats

### Reading: GET / QUERY

**Method**: `GET` or `QUERY`

Send the template as the JSON body. Query parameters are automatically bound to variables of the same name.

```bash
curl -X POST http://127.0.0.1:6583/bridge \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "$type": "array",
    "$map": {
      "@id": "?subject",
      "name": "?label"
    },
    "$from": ["urn:graph:sds"],
    "$where": [
      "?subject rdfs:label ?label"
    ],
    "$limit": 5,
    "@context": {
      "rdfs": "http://www.w3.org/2000/01/rdf-schema#"
    }
  }'
```

#### Reading Response

Returns a JSON array or object, depending on `$type` and result count:

- `$type: "array"` — always returns a JSON array
- `$type: "object"` — returns the first element (or `null` if empty)
- No `$type` — returns `null` for 0 results, single element for 1 result, array for n results

#### Pagination

Add `$pagination` to the template to enable pagination. The response is wrapped:

```json
{
  "data": [ ... ],
  "pagination": {
    "limit": 10,
    "total": 57,
    "totalPages": 6,
    "currentPageIndex": 0,
    "firstPage": { "offset": 0, "label": "1", "number": 1 },
    "prevPage": null,
    "currentPage": { "offset": 0, "label": "1", "number": 1 },
    "nextPage": { "offset": 10, "label": "2", "number": 2 },
    "lastPage": { "offset": 50, "label": "6", "number": 6 },
    "pages": [ ... ]
  }
}
```

Both `offset` and `limit` are required. Each can be a plain integer or a variable reference (e.g. `"?offset"`).

```json
{
  "$type": "array",
  "$map": { "@id": "?subject", "name": "?label" },
  "$where": [ "?subject rdfs:label ?label" ],
  "$pagination": { "offset": 0, "limit": 10 }
}
```

Query parameters can drive pagination:

```bash
curl -X POST http://127.0.0.1:6583/bridge \
  -H "Content-Type: application/json" \
  -d '{
    "$map": { "@id": "?subject", "name": "?label" },
    "$where": [ "?subject rdfs:label ?label" ],
    "$pagination": { "offset": "?offset", "limit": "?limit" },
    "@context": { "rdfs": "http://www.w3.org/2000/01/rdf-schema#" }
  }' \
  --data-urlencode "offset=20" \
  --data-urlencode "limit=10"
```

### Writing: POST / PUT / PATCH / DELETE

**Method**: `POST`, `PUT`, `PATCH`, or `DELETE`

Send a JSON body with two keys: `data` (the payload) and `template` (the mapping template):

```bash
curl -X POST http://127.0.0.1:6583/bridge \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "template": {
      "$map": { "@id": "?subject", "name": "?name" },
      "$post": [ "?subject a foaf:Person ; foaf:name ?name ." ],
      "@context": {
        "foaf": "http://xmlns.com/foaf/0.1/"
      }
    },
    "data": {
      "@id": "http://example.org/person/1",
      "name": "John Doe"
    }
  }'
```

Write operations return the computed **RDF Patch** as a text/plain string in N-Patch / RDF Patch format, showing exactly what triples would be added/removed.

**Dry Run**: Add the `Atic-Dry-Run: true` header to preview changes without applying them.

#### Writing with Method-Specific Patterns

Templates can define method-specific patterns using `$post`, `$put`, `$patch`, and `$delete`. This allows different WHERE patterns for reading vs. writing:

```json
{
  "$map": { "@id": "?subject", "name": "?name" },
  "$post": [
    "?subject a foaf:Person ;
             foaf:name ?name ."
  ],
  "@context": { "foaf": "http://xmlns.com/foaf/0.1/" }
}
```

## Template Keys Reference

### Control Keys (JSON Bridge)

| Key | Type | Description |
|-----|------|-------------|
| `$type` | `"array"` \| `"object"` | Output shape (see Reading Response section) |
| `$map` | object \| string | Maps SPARQL variables to JSON properties |
| `$where` | array of strings | SPARQL WHERE clause graph patterns |
| `$optional` | array of strings or nested arrays | SPARQL OPTIONAL block graph patterns (see Optional Blocks section) |
| `$post` | array of strings | SPARQL graph patterns for POST mutations |
| `$put` | array of strings | SPARQL graph patterns for PUT mutations |
| `$patch` | array of strings | SPARQL graph patterns for PATCH mutations |
| `$delete` | array of strings | SPARQL graph patterns for DELETE mutations |
| `$filter` | array of strings | SPARQL FILTER expressions |
| `$groupby` | array of strings | SPARQL GROUP BY variables |
| `$orderby` | array of strings | SPARQL ORDER BY expressions |
| `$limit` | integer | SPARQL LIMIT (supports variable reference like `"?limit"`) |
| `$offset` | integer | SPARQL OFFSET (supports variable reference) |
| `$distinct` | boolean | Adds DISTINCT to the SELECT clause |
| `$merge` | `"NONE"` \| `"DISTINCT"` \| `"MERGE"` \| `"COLLECT"` \| `"FIRST"` | Controls how results are merged |
| `$from` | string \| array | SPARQL FROM clause (graph URI or list of graph URIs) |
| `$to` | string \| array | Target graph for write operations |
| `$pagination` | object | Pagination config with `offset` and `limit` (see Pagination section) |
| `$default` | object | Default variable bindings (overridable by query params) |
| `$fragment` | string | Expands a resource using configured fragment properties |

### Context & Prefixes

| Key | Type | Description |
|-----|------|-------------|
| `@context` | object | Maps prefix names to URI namespaces (e.g. `"foaf": "http://xmlns.com/foaf/0.1/"`) |

## The `$map` Definition

The `$map` is the heart of the Bridge. It defines how SPARQL query results are transformed into JSON objects, or how JSON data is materialized into RDF triples.

### Simple Direct Mapping

A string maps the entire query result to a single value:

```json
"$map": "?label"
```

### Object Mapping

An object maps SPARQL variables to JSON properties:

```json
"$map": {
  "@id": "?person",
  "name": "?label",
  "email": "?mbox"
}
```

Each key becomes a JSON property. The value is a SPARQL variable reference that resolves from the query result.

### Special Keys in `$map`

| Key | Description |
|-----|-------------|
| `@id` | The SPARQL variable whose URI becomes the JSON `@id` (resource identity) |
| `@value` | The literal value of a typed literal |
| `@type` | The datatype URI for a typed literal |
| `$fragment` | Auto-expands a resource using configured fragment properties |

### Modifiers

Append a modifier after `$` to transform values:

```json
"$map": {
  "name": "?name$upper",
  "date": "?date$date:yyyy-MM-dd",
  "label": "?label$string",
  "title": "?title$capitalize"
}
```

| Modifier | Argument | Description |
|----------|----------|-------------|
| `$date` | `pattern` | Format dates: `$date:yyyy-MM-dd`, `$date:dd.MM.yyyy` |
| `$string` | — | Returns the literal's lexical form as a plain string |
| `$upper` | — | Uppercase |
| `$lower` | — | Lowercase |
| `$trim` | — | Trim whitespace |
| `$capitalize` | — | Capitalize first letter |

### Optional Blocks

Use `$optional` to add `OPTIONAL { ... }` blocks to the generated SPARQL query. Each entry in the array wraps its content in a separate `OPTIONAL` block.

#### Simple Patterns

A single pattern string creates one `OPTIONAL` block:

```json
{
  "$map": {
    "@id": "?person",
    "name": "?name",
    "title": "?title"
  },
  "$where": [ "?person a foaf:Person ; foaf:name ?name" ],
  "$optional": [ "?person foaf:title ?title" ],
  "@context": { "foaf": "http://xmlns.com/foaf/0.1/" }
}
```

This produces:

```sparql
SELECT ?person ?name ?title
WHERE {
  ?person a foaf:Person ;
          foaf:name ?name .
  OPTIONAL { ?person foaf:title ?title . }
}
```

Variables from `$optional` patterns that are listed in `$map` appear in the SELECT clause. If an optional pattern does not match, the corresponding JSON property is `null`.

#### Nested Arrays — Multiple Patterns in One OPTIONAL

To group multiple patterns into a single `OPTIONAL` block, use a nested JSON array:

```json
{
  "$optional": [
    ["?person foaf:title ?title"],
    ["?person schema:jobTitle ?job", "?person schema:department ?dept"],
    "?person foaf:mbox ?email"
  ]
}
```

This produces:

```sparql
OPTIONAL { ?person foaf:title ?title . }
OPTIONAL { ?person schema:jobTitle ?job . ?person schema:department ?dept . }
OPTIONAL { ?person foaf:mbox ?email . }
```

This is useful when patterns are logically related and should all be optional together — if one triple is missing, the rest of the patterns in the same `OPTIONAL` block also won't match.

Use the `$` prefix followed by a CURIE to access a specific RDF property of the current resource:

```json
"$map": {
  "@id": "?person",
  "name": "?label",
  "$foaf:knows": "?knows"
}
```

The `$foaf:knows` form requires `@id` to be present in the same `$map`. The Bridge looks up triples where the subject is the current resource and the predicate is the expanded CURIE (`http://xmlns.com/foaf/0.1/knows`).

### Nested Queries

A JSON object containing `$where` is treated as a **sub-query**. The Bridge executes it as a nested query with inherited bindings:

```json
"$map": {
  "@id": "?person",
  "name": "?name",
  "friends": {
    "$map": { "@id": "?friend" },
    "$where": [ "?person foaf:knows ?friend" ],
    "$limit": 5
  }
}
```

### Merging Strategies

Use `$merge` to control how results from multiple SPARQL rows are combined:

| Strategy | Description |
|----------|-------------|
| `"NONE"` | Keep results as-is (no merging) |
| `"DISTINCT"` | Skip duplicate resources (by `@id`) |
| `"MERGE"` | Merge properties; collect distinct values in arrays |
| `"COLLECT"` | Merge properties; collect ALL values in arrays (including duplicates) |
| `"FIRST"` | Merge properties; keep only the first occurrence of each property |

Example — collecting multiple labels for the same resource:

```json
{
  "$merge": "COLLECT",
  "$map": {
    "@id": "?subject",
    "labels": "?label"
  },
  "$where": [
    "?subject rdfs:label ?label"
  ]
}
```

Result:

```json
[
  {
    "@id": "http://example.org/person/1",
    "labels": ["John", "Juan", "Johan"]
  }
]
```

### Fragment Expansion

Use `$fragment` to auto-expand a resource by looking up its configured fragment settings. This pulls in a pre-defined set of properties for the resource:

```json
"$map": {
  "@id": "?person",
  "name": "?label",
  "details": { "$fragment": "?person" }
}
```

## Default Bindings & Query Parameters

### `$default` — Static Defaults

Provide default values that are resolved before query parameters:

```json
{
  "$default": {
    "limit": 10,
    "offset": 0,
    "status": "active"
  },
  "$map": { "@id": "?id", "name": "?name" },
  "$where": [
    "?id a foaf:Person ;
        foaf:name ?name .
        FILTER(?status = \"active\")
  ]
}
```

### Query Parameters — Dynamic Bindings

Query parameters automatically bind to variables of the same name. They override `$default` values:

```bash
curl -X POST http://127.0.0.1:6583/bridge \
  -H "Content-Type: application/json" \
  -d '{
    "$map": { "@id": "?id", "name": "?name" },
    "$where": [ "?id foaf:name ?name . LIMIT ?limit" ],
    "$default": { "limit": 10 }
  }' \
  --data-urlencode "limit=5"
```

Query parameter values are automatically parsed:
- Strings starting with `{` and `}` — parsed as JSON objects
- `"true"` / `"false"` — parsed as booleans
- Numeric strings — parsed as integers, longs, or doubles
- Everything else — kept as strings

## Prefixes

Prefixes are defined in the `@context` section. Only namespaces ending in `/` or `#` are registered as SPARQL prefixes:

```json
{
  "@context": {
    "foaf": "http://xmlns.com/foaf/0.1/",
    "schema": "https://schema.org/",
    "rdfs": "http://www.w3.org/2000/01/rdf-schema#",
    "ex": "http://example.org/"
  }
}
```

Prefixes can then be used in `$where` patterns as CURIEs:

```json
"$where": [
  "?person a foaf:Person ;
          foaf:name ?name .
  ?person schema:knows ?friend ."
]
```

## Complete Example

### Read — Paginated Person List with Friends

```json
{
  "$type": "array",
  "$merge": "COLLECT",
  "$default": { "offset": 0, "limit": 20 },
  "$map": {
    "@id": "?person",
    "name": "?name$capitalize",
    "description": { "$fragment": "?person" },
    "friends": {
      "$map": {
        "@id": "?friend",
        "name": "?friendName$upper",
        "email": "$foaf:mbox"
      },
      "$where": [
        "?person foaf:knows ?friend ."
      ],
      "$limit": 5
    },
    "createdAt": "?created$date:yyyy-MM-dd"
  },
  "$where": [
    "?person a foaf:Person ;
            foaf:name ?name ."
  ],
  "$orderby": ["?name"],
  "$pagination": {
    "offset": "?offset",
    "limit": "?limit"
  },
  "@context": {
    "foaf": "http://xmlns.com/foaf/0.1/",
    "schema": "https://schema.org/",
    "rdfs": "http://www.w3.org/2000/01/rdf-schema#",
    "xsd": "http://www.w3.org/2001/XMLSchema#"
  }
}
```

### Write — Create a Person

```bash
curl -X POST http://127.0.0.1:6583/bridge \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "template": {
      "$map": {
        "@id": "?person",
        "name": "?name",
        "type": "?type"
      },
      "$post": [
        "?person a ?type ."
      ],
      "@context": {
        "foaf": "http://xmlns.com/foaf/0.1/",
        "schema": "https://schema.org/"
      }
    },
    "data": {
      "@id": "http://example.org/person/42",
      "name": "Jane Smith",
      "type": "foaf:Person"
    }
  }'
```

## Error Responses

| Status | Description |
|--------|-------------|
| `400` | Bad request — invalid template or missing required fields |
| `401` | Unauthorized — missing or invalid token |
| `403` | Forbidden — insufficient permissions |
| `404` | Not found |
| `405` | Method not supported |
| `500` | Internal server error |

## Configuration

| Setting | Default | Description |
|---------|---------|-------------|
| `bridge.timeout` | `30000` ms | Timeout for Bridge operations |
| `bridge.defaulttemplate` | JSON snippet | Default template shown in the Bridge UI |

## Access Control

All Bridge operations respect ATIC's discretionary access control (DAC) model. You can only read from graphs you have permission to access, and write operations are subject to the same permissions.
