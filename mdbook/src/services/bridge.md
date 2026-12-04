# Bridge

The Bridge service provides configurable REST CRUD operations for your RDF data. Operations are defined via YAML files and mapped to SPARQL queries.

## How It Works

Bridge reads YAML configuration files from two locations:
1. The resources directory (`src/main/resources/de/dfki/sds/aticserver/cdce/`)
2. The `cdce` folder in the data directory (for dynamic configuration)

Each YAML file defines endpoints that map HTTP methods to SPARQL operations. The `ConfigDrivenCrudEndpoints` implementation registers these endpoints under the configured path (`config.cdceEndpointPath`).

## Configuration Files

YAML files define endpoint mappings. An example configuration is in the project at `atic-server/src/test/resources/de/dfki/sds/aticserver/cdce/person.yml`.

The configuration specifies:
- HTTP method and URL path
- The SPARQL query to execute
- How request parameters map to SPARQL variables
- Response serialization as JSON-LD

## Available Operations

Bridge supports all HTTP methods on the `/bridge` endpoint:

| Method | Description |
|--------|-------------|
| `GET` | Read / query resources |
| `POST` | Create new resources |
| `PUT` | Update existing resources |
| `PATCH` | Partial update of resources |
| `DELETE` | Remove resources |

Legacy GET requests to `/bridge` are also supported but the query method is preferred.

## Access Control

All Bridge operations respect ATIC's DAC model. You can only perform operations on graphs and resources you have permission to access.
