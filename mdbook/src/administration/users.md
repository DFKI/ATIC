# Users

Manage user accounts, groups, and their permissions through ATIC's administration APIs.

## Listing Users

```bash
curl -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/users
```

## Searching for a User

```bash
curl -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/user?query=admin
```

## Searching Principals (Users + Groups)

```bash
curl -H "Authorization: Bearer <TOKEN>" \
  "http://127.0.0.1:6583/principal?query=admin"
```

Response:
```json
{
  "principals": [
    {
      "uri": "https://example.org/group/admins",
      "name": "Administrators"
    }
  ]
}
```

## Listing Agents

```bash
curl -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/agents
```

## Graph Access Management

### View Graph Permissions

```bash
curl -H "Authorization: Bearer <TOKEN>" \
  "http://127.0.0.1:6583/graph/access?uri=https://example.org/graph/a"
```

Response:
```json
{
  "https://example.org/graph/a": [
    {
      "principalName": "Administrators",
      "principalUri": "https://example.org/group/admins",
      "principalShareUri": "https://example.org/share/admins",
      "permission": "ADMIN",
      "type": "group"
    }
  ]
}
```

### Share/Unshare Graphs

Grant or revoke graph permissions to users and groups:

```bash
# Grant READ access
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  http://127.0.0.1:6583/graph/share \
  -d '{"graphs": ["https://example.org/graph/a"], "groups": ["https://example.org/group/editors"], "permission": "EDIT"}'

# Revoke access
curl -X DELETE \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  http://127.0.0.1:6583/graph/share \
  -d '{"graphs": ["https://example.org/graph/a"], "groups": ["https://example.org/group/editors"], "permission": "EDIT"}'
```

### Resource Access Management

```bash
# Check resource permissions
curl -H "Authorization: Bearer <TOKEN>" \
  "http://127.0.0.1:6583/resource/access?uri=https://example.org/resource/a"

# Grant resource permissions
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  http://127.0.0.1:6583/resource/share \
  -d '{"resources": ["https://example.org/resource/a"], "groups": ["https://example.org/group/viewers"], "permission": "READ"}'
```

## Permission Levels

| Level | Code | What it means |
|-------|------|---------------|
| READ | 1 | Can view triples in a graph |
| REFER | 2 | Can reference resources (use ontology classes) without modifying them |
| EDIT | 3 | Can add and remove triples |
| ADMIN | 4 | Full control, including graph deletion |

## Creating Users and Groups

Users can be created via registration (`/auth/register`) or by an administrator. Groups can be created through the ATIC APIs. Once created, users can be assigned to groups, and groups can receive permissions on graphs and resources.
