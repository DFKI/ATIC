# Administration

ATIC provides administrative APIs for managing users, groups, and system features. These are accessible through the REST API and the web application.

## Admin APIs

### Users

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/users` | List all users |
| `GET` | `/user` | Search for a user |
| `GET` | `/agents` | List agents |
| `GET` | `/principal` | Search principals (users and groups) |

### Agent Management

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/agent:enable` | Enable the agent system |
| `POST` | `/agent:disable` | Disable the agent system |

### Session Management (for Agents)

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/session` | Start a new agent session |
| `GET` | `/session` | List active sessions |
| `GET` | `/session/{agentUsername}/{sessionId}` | Get session details |
| `DELETE` | `/session/{agentUsername}/{sessionId}` | Remove a session |
| `POST` | `/session/{agentUsername}/{sessionId}/messages` | Send a message |
| `PUT` | `/session/{agentUsername}/{sessionId}/title` | Set session title |
| `SSE` | `/session/{agentUsername}/{sessionId}/stream` | Stream agent responses |

### Query Logger

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/querylogger:enable` | Enable query logging |
| `POST` | `/querylogger:disable` | Disable query logging |

## Web Interface

The administration features are also available through the ATIC web application. Navigate to the relevant pages from the home page.

## Graph and Resource Sharing

Administrators can manage permissions for graphs and resources:

### Graph Sharing

```bash
# Share a graph with a group
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  http://127.0.0.1:6583/graph/share \
  -d '{
    "graphs": ["https://example.org/graph/a"],
    "groups": ["https://example.org/group/admins"],
    "permission": "READ"
  }'

# Check graph access
curl -H "Authorization: Bearer <TOKEN>" \
  "http://127.0.0.1:6583/graph/access?uri=https://example.org/graph/a"

# Remove a share
curl -X DELETE \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  http://127.0.0.1:6583/graph/share \
  -d '{
    "graphs": ["https://example.org/graph/a"],
    "groups": ["https://example.org/group/admins"],
    "permission": "READ"
  }'
```

### Resource Sharing

```bash
# Share a resource
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  http://127.0.0.1:6583/resource/share \
  -d '{
    "resources": ["https://example.org/resource/a"],
    "groups": ["https://example.org/group/admins"],
    "permission": "READ"
  }'

# Check resource access
curl -H "Authorization: Bearer <TOKEN>" \
  "http://127.0.0.1:6583/resource/access?uri=https://example.org/resource/a"
```

## Switching Users

Administrators can authenticate as another user using the admin secret mode (see [Login](./user-management/login.md)).
