# Query Logger

The Query Logger records all database queries executed by ATIC. It is a debugging and auditing tool accessible through the REST API.

## Enabling and Disabling

The query logger must be explicitly enabled and is controlled via API calls:

```bash
# Enable
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/querylogger:enable

# Disable
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/querylogger:disable
```

## Use Cases

### Debugging

When something goes wrong with a query or feature, the Query Logger shows exactly what SQL was executed. This helps identify slow queries, incorrect queries, or failed operations.

### Auditing

Track who did what and when — which users modified which data and when graphs were created or deleted.

### Performance Analysis

Identify performance bottlenecks: queries that take longer than expected, patterns of frequent queries that could be cached.

## Programmatic Access

From Java code, enable the query logger programmatically:

```java
datasetGraph.enableQueryLogger("/path/to/logger.db");
```

The logger stores its data in a separate SQLite database for query performance. Disable it with `datasetGraph.disableQueryLogger()`.
