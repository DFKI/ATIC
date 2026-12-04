# User Management

ATIC provides complete user and group management capabilities, including authentication, registration, and password management. The system uses JSON Web Tokens (JWT) for authentication.

## How Authentication Works

1. Register a user (or use the default admin account)
2. Authenticate with username and password via `/auth/token`
3. The server returns a JWT access token
4. Include the token as a Bearer token in the `Authorization` header for all subsequent requests

## Registration

User registration can be enabled or disabled via configuration. When enabled (`registration.enabled=true`):

```bash
curl -X POST http://127.0.0.1:6583/auth/register \
  -d "firstname=John" \
  -d "lastname=Doe" \
  -d "email=john@example.org" \
  -d "username=jdoe"
```

**Important:** ATIC generates a password for you and returns it in the response. The password is also stored in a `passwords.json.generated` file for reference.

Registration can be toggled off via `registration.enabled=false`, in which case the registration page and endpoint are disabled.

## Login

```bash
curl -X POST http://127.0.0.1:6583/auth/token \
  -d "username=jdoe" \
  -d "password=secret"
```

Response:
```json
{
  "access_token": "<TOKEN>",
  "successful": true,
  "redirect": "/"
}
```

## Change Password

```bash
curl -X PUT \
  -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/auth/password \
  -d "oldpassword=old&newpassword=new"
```

## Logout

```bash
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/auth/logout
```

## Current User

```bash
curl -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/auth/me
```

## Admin Secret Login

Administrators can log in as any user using the admin secret mode:

```bash
curl -X POST http://127.0.0.1:6583/auth/su/admin \
  -H "Authorization: Bearer admin-secret"
```

This requires `adminsecret.enabled=true` and the `ATIC_ADMIN_SECRET` environment variable to be set.

## User and Group Management APIs

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/user` | Search for a user |
| `GET` | `/users` | List all users |
| `GET` | `/agents` | List agents |
| `GET` | `/principal` | Search principals (users + groups) |

## Permission Levels

ATIC's DAC defines four permission levels:

| Level | Code | Description |
|-------|------|-------------|
| READ | 1 | Can view triples |
| REFER | 2 | Can reference resources (e.g., use ontology classes) |
| EDIT | 3 | Can add and remove triples |
| ADMIN | 4 | Full control including graph deletion |
