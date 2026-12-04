# Introduction

ATIC is a specialized quadstore — a database for storing and querying RDF data organized by named graphs — built specifically for enterprise knowledge management scenarios. It provides user authentication, granular access control, change tracking, and a full-featured web application on top of an SQLite-backed RDF store.

## What sets ATIC apart

Typical RDF stores like Apache Jena TDB2, Virtuoso, or GraphDB are excellent for storing and querying semantic data. But they were designed with open-web use cases in mind and typically lack features that enterprise environments require: built-in user authentication, granular resource-level access control, provenance tracking, or support for non-RDF data sources. ATIC fills that gap.

ATIC was developed at the German Research Center for Artificial Intelligence (DFKI) as part of research on **Corporate Memories** — computer systems that continuously collect, update, and structure organizational knowledge for tasks like context-sensitive information delivery and AI-assisted knowledge work.

## How this book is organized

This documentation follows the structure of the ATIC web application. You'll find sections on:

- **Getting Started** — what ATIC is, how to build and run it, and key configuration options
- **Services** — the endpoints and tools ATIC provides: SPARQL, Invex, Bridge, Blob, and Vue Components
- **Settings** — configuring how ATIC presents your data, including the Fragment system
- **User Management** — login, registration, and password management
- **Administration** — user and group administration, query logging
- **Demos** — ready-to-use demo applications showcasing ATIC's capabilities: graph management, molecule browsing, ontology work, RML mapping, and more

## A quick tour

When you start ATIC and log in, you're presented with a home page organized into the same sections listed above. Each section is a group of related tools:

- Use the **SPARQL** endpoint to query your RDF data with standard SPARQL queries
- Use the **Invex** endpoint for index-free traversal of your graph
- Use **Bridge** for configurable REST CRUD operations defined via YAML
- Use **Fragment Settings** to define how your data should be presented (which properties to include, multilingual support, etc.)
- Upload RDF data in various formats via the Upload endpoint
- Explore demo applications for graph visualization, molecule browsing, and more

## Technical foundation

ATIC is a Java application that implements Apache Jena's `DatasetGraph` and `Graph` interfaces, ensuring full compliance with RDF standards and compatibility with existing Jena-based tooling. For persistence, it uses SQLite — chosen for its lightweight, serverless nature and ease of embedding. A server component built with Javalin provides a REST API and serves Vue.js-based frontends. The code is open source under the Apache License 2.0 and publicly available on [GitHub](https://github.com/DFKI/ATIC).

The server defaults to port `6583` on `127.0.0.1`. Start it with:

```bash
export JWT_SECRET="my-secret"
java -jar atic.jar
```
