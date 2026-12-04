# What is ATIC?

ATIC is a specialized quadstore for storing, querying, and managing RDF data in enterprise settings. Think of it as a triplestore that comes with everything you need to use in a real organization — authentication, access control, change tracking, and tools for working with organizational knowledge.

## The name

ATIC is an acronym derived from four core properties of the system:

- **A**ccess Control — granular permissions for who can read, write, or administer data
- **T**ime-dependency — tracking when data changes with patch-based auditing
- **I**ndividual-centric — managing users, groups, and their relationships
- **C**ontext-focused — organizing data in named graphs for domain-specific contexts

The name is also inspired by the English word *attic* — an architectural superstructure of a building. This symbolizes ATIC's role as a meta-layer that sits above your organization's data, providing structure and organization.

## The problem ATIC solves

RDF triplestores like Apache Jena TDB2, Virtuoso, or GraphDB are excellent for storing and querying semantic data. But they were designed with open-web use cases in mind and typically lack features that enterprises require:

| Feature | Typical RDF Stores | ATIC |
|---------|--------------------|------|
| User authentication | External or missing | Built-in with JWT |
| Access control | Graph-level (RBAC) | Resource-level (DAC) |
| Change tracking | Limited | RDF Patch-based auditing |
| Confidence in data | Not supported | Confidence values per triple |
| Non-RDF data integration | Manual effort | Virtual graphs |
| Ready-to-use frontends | Rarely included | Full web application |

If you've ever tried to use a raw triplestore in production and found yourself building authentication, permission systems, or change-logging on top of it, ATIC is what you wish it had been.

## What ATIC is built on

ATIC is a Java application built on well-established open-source components:

- **Apache Jena 5.6.0** — Implements Jena's `DatasetGraph` and `Graph` interfaces for full RDF/SPARQL compliance
- **SQLite** — Lightweight, serverless database backend; no separate database server to manage
- **Javalin** — Kotlin/Java web framework serving the REST API and frontends
- **Vue.js** — Single-page frontend application
- **JSON Web Tokens (JWT)** — Standard authentication mechanism

Because ATIC implements Jena interfaces, any code that works with a Jena `DatasetGraph` can work with ATIC. This means your existing Jena-based tools and pipelines can be adapted with minimal changes.

## Core capabilities

ATIC provides these capabilities as a starting point, with more planned:

**RDF storage & retrieval** — Store, query, and manage RDF data using SPARQL. Supports RDF-star (quoted triples).

**Discretionary Access Control (DAC)** — Fine-grained permissions on individual graphs and resources, modeled after cloud storage sharing: folders = RDF graphs, documents = RDF resources. Four permission levels: READ, REFER, EDIT, ADMIN.

**Confidence-attributed triples** — Each triple can carry a confidence score [0, 1], useful when AI agents automatically extract or modify data.

**RDF Patch Emitter** — Every transaction generates an RDF Patch capturing what changed. Patches are stored in a separate database for external synchronization (e.g., full-text search, audit trails).

**Virtual graphs** — Access non-RDF data sources (like file servers via WebDAV) as if they were RDF graphs, without materializing the data.

**Molecule endpoint** — Retrieve a "molecule" of a resource: its RDF excerpt with all incoming and outgoing triples, returned as JSON-LD. Ideal for building user interfaces.

**Configurable CRUD endpoints** — Define custom REST endpoints via YAML files that map operations to SPARQL queries with JSON-LD responses.

## Who is ATIC for?

ATIC targets computer scientists, developers, and knowledge engineers who work with RDF and knowledge graphs in organizational contexts. You might use ATIC if you:

- Need a quadstore with built-in access control for sharing data between teams
- Are building a Corporate Memory system for context-sensitive information delivery
- Want to track who changed what and when in your knowledge graph
- Are developing AI agents that read and write to knowledge graphs and need confidence tracking
- Need to serve RDF data as JSON-LD documents (molecules) for web applications
- Want to integrate non-RDF data sources (file servers, legacy systems) as virtual RDF graphs

ATIC is not just a database — it's a complete system with a web interface, APIs, and tools that let you focus on your knowledge data rather than infrastructure.
