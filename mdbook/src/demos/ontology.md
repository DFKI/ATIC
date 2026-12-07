# Ontology

The Ontology demo demonstrates deriving ontologies from your RDF data. ATIC can automatically generate ontology definitions (classes and properties) from the data in your graphs.

## Endpoint

```bash
POST /graph/derived-ontology
```

## How It Works

ATIC's RDFS analyzer examines your RDF data and infers class hierarchies, property definitions, and other ontology structures. This is useful when:
- You have data but no formal ontology — ATIC can suggest one
- You want to understand the structure of your data at a glance
- You need a starting point for building a shared vocabulary

## Derived Ontologies

The derived ontology is computed from the ABox (instance data) and can be stored as a separate graph for reference.

```bash
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/graph/derived-ontology
```

## Bridge Templates

ATIC can also derive bridge templates from ontology structures, making it easier to expose ontology-defined entities through the Bridge CRUD service.

```bash
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/graph/derived-bridge-template
```

## RDFS Analyzer

The RDFS analyzer component (`RdfsAnalyzer`) in atic-sqlite provides:
- Class hierarchy inference from `rdf:type` patterns
- Property range and domain inference
- Definition construction from the ABox (instance data) to the ontology (TBox)

## Use Cases

- Exploring the structure of imported data
- Building a shared vocabulary from existing data
- Providing class definitions for fragment settings
- Understanding what concepts exist in your knowledge graph
