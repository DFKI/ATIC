# Fragments

Fragment Settings define how ATIC should present RDF resources as structured JSON. Instead of returning raw triples, fragments let you declare which properties to include, how to rank them, and how to handle edge cases like multilingual labels.

## Why Fragments?

In a typical knowledge graph, a resource might have dozens of properties. When building a user interface, you usually only need a subset of them, and you want them in a specific order. Fragments solve this by letting you declare the presentation schema once and reuse it everywhere.

## Creating a Fragment

Open the Fragment Settings page (`/app/fragments.html`) and click **New Entry** (or **Load Default** to start from a sensible template).

Each fragment consists of **properties**, where each property defines:

| Field | Description |
|-------|-------------|
| **Key** | The JSON key used in the output (e.g., `label`, `name`, `type`) |
| **Language Aware** | If enabled, selects the appropriate language-tagged value based on the `Accept-Language` header |
| **Property Inheritance** | If enabled, falls back to parent class properties when no direct value is found |
| **Multivalued** | If enabled, returns ALL values as a JSON array instead of just one |
| **RDF Property Ranking** | Ordered list of property URIs to try, in priority order |

## Example: Person Fragment

Here's a typical fragment for a person resource:

```json
{
  "properties": [
    {
      "key": "label",
      "languageAware": true,
      "propertyInheritance": false,
      "multivalued": false,
      "properties": [
        { "@id": "http://www.w3.org/2000/01/rdf-schema#label" }
      ]
    },
    {
      "key": "icon",
      "languageAware": false,
      "propertyInheritance": true,
      "multivalued": false,
      "properties": [
        { "@id": "https://schema.org/image" }
      ]
    },
    {
      "key": "tags",
      "languageAware": false,
      "propertyInheritance": false,
      "multivalued": true,
      "properties": [
        { "@id": "http://example.org/tag" }
      ]
    }
  ]
}
```

This fragment would produce output like:

```json
{
  "@id": "http://example.org/alice",
  "label": "Alice",
  "icon": { "@id": "http://example.org/images/alice.png" },
  "tags": [
    { "@value": "developer", "@language": "en" },
    { "@value": "admin", "@language": "en" },
    { "@value": "user", "@language": "en" }
  ]
}
```

## Multivalued Properties

When `multivalued` is set to `true`, ALL values of the property are returned as a JSON array instead of just one. This is useful for properties like tags, categories, or phone numbers — anything where a resource can have multiple values.

Without `multivalued`, the fragment system picks the first matching value according to your ranking list.

## Property Inheritance

When `propertyInheritance` is enabled, ATIC walks up the `rdfs:subClassOf` hierarchy to find a value. For example, if `ex:SoftwareEngineer` doesn't have an `rdfs:label` but `ex:Person` does, the label will be inherited.

This is particularly useful for the `icon` or `type` properties, where you want instances to fall back to their class's definition.

## Template-Based Properties

Besides property URIs, you can also define **templates** — string patterns that combine multiple properties into one output value. For example:

```
{first} {last}
```

This would combine the `first` and `last` properties into a full name.

## Managing Fragments

### Creating

1. Click **New Entry**
2. Add properties with the **Add Property** button
3. For each property, enter a key and add RDF property URIs
4. Configure language awareness, inheritance, and multivalued options
5. Click **Save**

### Editing

1. Find the fragment in the list
2. Click **Edit** on the entry
3. Modify the properties
4. Click **Save**

### Deleting

1. Find the fragment in the list
2. Click the trash icon on the entry
3. Confirm the deletion

### Loading Defaults

Click **Load Default** in the edit dialog to populate the form with a standard set of properties: `label`, `comment`, `type`, and `icon`.

## Fragment Tester

The right panel of the Fragment Settings page contains a **Fragment Tester**. Enter a resource URI and a language, then click **Fetch Fragment** to see how ATIC renders that resource using your defined fragment settings.

This is an invaluable debugging tool — it lets you see the exact JSON-LD output before integrating it into your application.

## Saving and Loading

Fragments are stored in the ATIC database and can be scoped to specific graphs or groups. When you load a fragment for a resource, ATIC finds the matching fragment definition and applies it to produce the output.
