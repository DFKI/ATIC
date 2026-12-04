# Change Password

Update your password through the web interface at `/app/changepw.html` or via the REST API.

## API

```bash
curl -X PUT \
  -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/auth/password \
  -d "oldpassword=old&newpassword=new"
```

## Web Interface

Navigate to `/app/changepw.html`, enter your old and new passwords, and submit.

## Admin Reset

If you've lost access to your account, contact an administrator. Admins can use the user management APIs (`/users`, `/user`) to view and manage user accounts.
