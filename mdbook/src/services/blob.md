# Blob

The Blob service (BlobGraph) manages binary file uploads, listing, and serving. It is available in ATIC since version 1.12.0.

## Endpoints

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/blob` | Upload a file |
| `GET` | `/blob` | List available blobs |
| `GET` | `/blob/serve/*` | Serve a blob file |
| `GET` | `/blob/{path*}` | Get blob URI |
| `DELETE` | `/blob` | Delete blobs |
| `PUT` | `/blob/rename` | Rename a blob |
| `POST` | `/blob/copy` | Copy a blob |
| `POST` | `/blob/paste` | Paste a blob |
| `POST` | `/blob/move` | Move a blob |

## Uploading Files

```bash
curl -X POST \
  -H "Authorization: Bearer <TOKEN>" \
  -F "file=@photo.jpg" \
  http://127.0.0.1:6583/blob
```

## Listing Blobs

```bash
curl -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/blob
```

## Serving Files

Access uploaded files through the serve endpoint, which returns the file with the appropriate `Content-Type` header:

```bash
curl -H "Authorization: Bearer <TOKEN>" \
  http://127.0.0.1:6583/blob/serve/http://example.org/files/photo.jpg
```

In HTML, reference files directly:

```html
<img src="/blob/serve/http://example.org/files/photo.jpg" alt="Photo">
```

## File Operations

- **Rename** — Change a blob's name/URI
- **Copy** — Duplicate a blob to a new location
- **Paste** — Complete a copy operation with the target location
- **Move** — Relocate a blob

```bash
curl -X PUT \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  http://127.0.0.1:6583/blob/rename \
  -d '{"oldUri": "http://example.org/old.jpg", "newUri": "http://example.org/new.jpg"}'
```

## Access Control

Blob access respects ATIC's DAC model. You need permission on the resource that references the blob to perform operations on it.
