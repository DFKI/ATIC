# RML

Map non-RDF data to RDF using RML (RDF Mapping Language). The RML execution endpoint processes mapping rules and generates RDF triples.

## Endpoint

```bash
POST /rml/execution
```

## How It Works

RML provides a declarative way to describe how data from CSV, JSON, XML, or databases maps to RDF triples. Instead of writing custom transformation code, you define a mapping document and let ATIC generate the triples.

## Usage

The RML demo in ATIC shows how to define mappings and preview the resulting RDF data. The endpoint executes RML mappings and returns the generated RDF.

## Integration

RML mappings in ATIC can:
- Output directly into named graphs in the quadstore
- Respect access control permissions
- Be combined with fragment settings for data presentation

## Next Steps

Explore the RML demo to experiment with different data sources and mapping configurations.
