# Vue Components

ATIC provides a service for storing, managing, and previewing Vue.js frontend components. This is useful for building custom UI extensions on top of ATIC.

## Endpoints

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/vue-components` | Create or update a Vue component |
| `GET` | `/vue-components` | List all Vue components |
| `DELETE` | `/vue-components` | Delete a Vue component |
| `GET` | `/vue-components/zip` | Download components as a zip file |
| `GET` | `/vue-sandbox/*` | Preview components in a sandbox |

## Creating Components

```bash
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  http://127.0.0.1:6583/vue-components \
  -d '{"name": "my-component", "code": "..."}'
```

## Previewing in Sandbox

The Vue sandbox at `/vue-sandbox/` lets you preview components directly in your browser. Navigate to the sandbox URL to see your components rendered.

## Downloading

Download all stored components as a zip file for use in external projects:

```bash
curl -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/vue-components/zip \
  --output components.zip
```

## Access Control

Component operations respect ATIC's DAC model. You need appropriate permissions to create, read, or delete components.
