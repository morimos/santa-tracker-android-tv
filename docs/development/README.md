# Development

[Project overview](../../README.md) · [Contributing](../../CONTRIBUTING.md)

Start from `develop`. The two Android modules build from the files in this
repository. A normal build uses the Gradle wrapper and does not run the
importers or fetch Google's Web project.

| Task | Guide |
| --- | --- |
| Build a debug app or sign a local release | [Build and install](build.md) |
| Trace input, drawing, stored data or the journey clock | [Architecture](architecture.md) |
| Run checks, simulate a journey or compare performance | [Testing](testing.md) |
| Verify the origin of a file or regenerate approved resources | [Assets and provenance](assets.md) |
| Change TV text or rebuild a language pack | [Language packs](translations.md) |

Before changing a port, review the [repository instructions](../../AGENTS.md)
and [source credits](../../LICENSES.md). For a wording correction, start with
the [translator's guide](../translations.md).

## Historical results

The [tracker comparison](archive/tracker-comparison.md) covers the camera
and delivery changes between 0.47.0 and 0.50.0. [Earlier device checks](archive/device-checks.md)
summarize previous TV and emulator runs. See
[TV compatibility](../compatibility.md) for current device coverage.
