# Data model

Nothing is stored by this mission.

| Thing | Holds | Lives |
|---|---|---|
| `StoreAdapter` | name, way to open | made once per start |
| Announcement | class name, jar or jars it was found in | only while the start chooses |
| Chosen adapter | the open `Store`, the class loader of the folder | until the server ends |

Refused starts and their order: [contracts/settings.md](contracts/settings.md).
