# Login

Authenticate to ATIC using the login endpoint at `/auth/token` or the web interface at `/app/login.html`.

## Web Login

Navigate to `/app/login.html` to access the web login page. Enter your username and password, and the system issues a JWT token stored in a cookie.

## API Login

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

## Admin Secret Login

When `adminsecret.enabled=true`, administrators can authenticate as any user by providing the admin secret as a bearer token:

```bash
curl -X POST http://127.0.0.1:6583/auth/su/admin \
  -H "Authorization: Bearer $ATIC_ADMIN_SECRET"
```

This allows admins to log in directly as another user.

## Authentication for All Requests

For every other API call, include the JWT token:

```bash
-H "Authorization: Bearer <TOKEN>"
```

Public endpoints that do **not** require authentication:
- `/auth/register` — Register a new user
- `/auth/token` — Login

All other endpoints require a valid token.

## Troubleshooting

- **401 Unauthorized** — Missing, expired, or invalid token. Re-login.
- **Registration returns 404** — Registration is disabled (`registration.enabled=false`). Contact an administrator.
- **Admin secret login fails** — Admin secret mode may be disabled, or the secret is incorrect.
