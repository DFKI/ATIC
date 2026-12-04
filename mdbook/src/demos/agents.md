# Agents

ATIC supports AI agents that can read from and write to the knowledge graph. The agent system provides session-based interaction with agents via a REST API.

## Enabling Agents

Agents must be explicitly enabled:

```bash
# Enable
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/agent:enable

# Disable
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/agent:disable
```

## Agent Architecture

Agents interact with ATIC through the quadstore:
1. **Read** — Query the knowledge graph using SPARQL or the Molecule endpoint
2. **Process** — Use retrieved data in agent logic
3. **Write** — Add, modify, or delete triples via SPARQL UPDATE

## Session Management

Agents use sessions to maintain state across interactions. The session API provides:

### Create a Session

```bash
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/session
```

### List Active Sessions

```bash
curl -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/session
```

### Get Session Details

```bash
curl -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/session/{agentUsername}/{sessionId}
```

### Remove a Session

```bash
curl -X DELETE \
  -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/session/{agentUsername}/{sessionId}
```

### Send a Message

```bash
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  http://127.0.0.1:6583/session/{agentUsername}/{sessionId}/messages \
  -d '{"message": "Find all persons in the engineering department"}'
```

### Set Session Title

```bash
curl -X PUT \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  http://127.0.0.1:6583/session/{agentUsername}/{sessionId}/title \
  -d '{"title": "Department exploration"}'
```

### Stream Agent Responses (SSE)

Agent responses are delivered via Server-Sent Events (SSE):

```
GET /session/{agentUsername}/{sessionId}/stream
```

The SSE stream delivers agent messages in real-time as they are generated.

## Confidence Values

ATIC supports `AticTriple`, which extends Jena's `Triple` with a confidence value [0, 1]. Agents can use this to express certainty about extracted or inferred data. This is useful when:
- Extracting information from unstructured text
- Classifying entities based on ML models
- Reconciling data from conflicting sources

## Use Cases

- **Information extraction** — Agents read documents and add entities to the graph
- **Knowledge graph completion** — Agents predict missing relationships
- **Data quality monitoring** — Agents detect inconsistencies
- **Automated ontology population** — Agents extract terms from text corpora
