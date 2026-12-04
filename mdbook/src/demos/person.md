# Person

The Person demo showcases CRUD operations on person records using Bridge's configurable endpoints. The configuration is defined in `person.yml`.

## How It Works

Bridge (`ConfigDrivenCrudEndpoints`) reads YAML files and automatically registers REST endpoints. An example `person.yml` configuration is in `atic-server/src/test/resources/de/dfki/sds/aticserver/cdce/person.yml`.

The configuration maps HTTP methods (GET, POST, PUT, DELETE) to SPARQL operations for person resources. Responses are serialized as JSON-LD.

## Using the Person Demo

Access the Bridge endpoint that was configured for person operations. The exact path depends on the `cdceEndpointPath` configuration.

## Key Features

### Multi-Language Labels

Person records include labels in multiple languages. The Bridge endpoint can select the appropriate language based on the request context.

### Rich Data Model

The person example demonstrates:
- Multiple properties (name, email, etc.)
- Relationships between persons (manager, department)
- Nested resource references

### JSON-LD Output

All responses from Bridge are JSON-LD, making them directly consumable by web applications and semantic tools.

## Configuration Example

A typical Bridge YAML configuration defines:

```yaml
# person.yml - example configuration
endpoints:
  - method: GET
    path: /persons
    sparql: "SELECT ?s ?p ?o WHERE { ?s a <http://schema.org/Person> . ?s ?p ?o }"
    
  - method: POST
    path: /person
    sparql: "INSERT DATA { GRAPH <...> { ?s a <http://schema.org/Person> . } }"
```

See the [Bridge](../services/bridge.md) page for more details on Bridge configuration.
