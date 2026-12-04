# Configuration

ATIC can be configured through CLI arguments, environment variables, or a `atic.toml` file in the working directory. The configuration system uses TOML format.

## Configuration Sources

Options are read in this order (highest priority first):

1. **CLI arguments** — e.g., `java -jar atic.jar --port 9000`
2. **Environment variables** — e.g., `ATIC_PORT=9000`
3. **`atic.toml` file** — in the working directory

For environment variables, the convention is: an option named `instance.name` becomes `ATIC_INSTANCE_NAME` (prefix `ATIC_`, dots replaced by underscores, uppercase).

## Key Options

Refer to `java -jar atic.jar --help` for the full list of options. Common options include:

| Option | Default | Description |
|--------|---------|-------------|
| `port` | 6583 | HTTP server port |
| `instance.name` | — | Display name for this ATIC instance |
| `jwt.secret` | *(required)* | Secret key for signing JWT tokens |
| `registration.enabled` | `true` | Allow user self-registration |
| `adminsecret.enabled` | `true` | Enable admin secret login mode |
| `switchuser.enabled` | `true` | Enable admin switch-user feature |

## Required Settings

### JWT Secret

You **must** set `JWT_SECRET` (environment variable) or `jwt.secret` (TOML/CLI). Without it, the server cannot issue or validate authentication tokens:

```bash
export JWT_SECRET="a-strong-random-secret"
```

### Instance Name

Set `instance.name` to identify your ATIC deployment. It appears in the login page and the `/about` endpoint.

## Feature Flags

Several features can be enabled or disabled via configuration:

| Option | Description |
|--------|-------------|
| `registration.enabled` | When `false`, the registration page returns 404 |
| `adminsecret.enabled` | When `true`, admins can log in as any user using an admin secret |
| `switchuser.enabled` | When `true`, admin users can switch to any other user via JWT |

## ATIC_ADMIN_SECRET

When admin secret mode is enabled, the environment variable `ATIC_ADMIN_SECRET` holds the secret value that admins must provide to log in as another user:

```bash
export ATIC_ADMIN_SECRET="your-admin-secret"
```

## Logging

ATIC uses Java's `java.util.logging`. The `print.log` option controls whether detailed log messages are output. Logs are written to the console by default.
