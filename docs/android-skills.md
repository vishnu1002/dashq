# Android agent skills

Third-party skills from Google's [android/skills](https://github.com/android/skills) repository,
installed into `.opencode/skills/` so OpenCode agents can load them.

- Source: <https://github.com/android/skills>
- Installed commit: `8e780adf75c24cefcd8d0f239c4b9cd0a4227724`
- Installed on: 2026-12-20
- License: Apache 2.0 - see [`.opencode/android-skills-LICENSE.txt`](../.opencode/android-skills-LICENSE.txt)

## Installed skills

| Skill id | Source path | Why it is here |
| --- | --- | --- |
| `adaptive` | `jetpack-compose/adaptive` | Window sizes, foldables, multi-pane layouts, state across config changes |
| `jetpack-compose-performance` | `jetpack-compose/jetpack-compose-performance` | Recomposition and frame-time analysis |
| `migrate-xml-views-to-jetpack-compose` | `jetpack-compose/migration/migrate-xml-views-to-jetpack-compose` | Migrating the remaining XML/View code |
| `anr-audit-and-fix` | `performance/anr-audit-and-fix` | ANR risks and stack-dump triage |
| `r8-analyzer` | `performance/r8-analyzer` | Keep-rule cleanup and APK size |
| `android-permissions-security` | `security/android-permissions-security` | BLE/notification permissions and IPC components |
| `edge-to-edge` | `system/edge-to-edge` | System bars and insets in Compose |
| `testing-setup` | `testing/testing-setup` | Unit, UI, screenshot and E2E test strategy |
| `agp-9-upgrade` | `build-system/agp/agp-9-upgrade` | AGP 9 specifics (this project uses AGP 9.1) |
| `android-profiler` | `profilers/android-profiler` | Perfetto traces, jank, startup, memory |
| `glance-appwidget-updates-and-memory` | `system/glance-appwidget-updates-and-memory` | Widget updates/memory if we move the widget to Glance |
| `glance-canonical-layouts` | `system/glance-canonical-layouts` | Canonical widget layouts |

Project-specific skills (`dashq-ble`, `dashq-verify`) are written locally and live beside them.

## Updating

The upstream repo changes over time. To refresh:

```powershell
git clone --depth 1 https://github.com/android/skills.git $env:TEMP\android-skills
# copy the wanted directories into .opencode\skills\
```

Then update the commit hash above. If the Android CLI is installed, `android skills add <id> --project=.`
does the same thing. Not every upstream skill is installed - only the ones relevant to this project.

## Attribution

These skill instructions are Google's, published under the Apache License 2.0. They are
instructions for the agent, not part of the dashq source; review them before relying on them.
