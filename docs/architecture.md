# Architecture

VitaSync is a single Android app module with three layers. The domain layer uses Kotlin data types and pure aggregations. The data layer has a Room DAO, DataStore preferences, a Keystore-backed vault and a Hilt-provided repository. A shared MVVM state drives Compose, while Glance and WorkManager access the same repository without launching the activity.

```mermaid
flowchart LR
    A[Compose activity] --> V[WellnessViewModel]
    V --> R[Repository]
    W[Glance widgets] --> R
    J[WorkManager] --> R
    R --> D[(Room)]
    R --> P[(DataStore)]
    R --> K[Android Keystore]
```

Each record stores a UTC epoch-millisecond creation time and the local calendar day chosen at logging time. Traveling across time zones changes what the app considers today. Existing entries keep their assigned date. Entries use UUIDs except for daily weight, sleep, check-in, cycle and habit completions, which have stable keys for upserts. Meal reuse copies a snapshot into new entries. Historical views operate on the selected calendar day and edit forms can move existing logs to another date.

The latest weight is the latest recorded value at or before the selected date. The moving average uses only recorded observations in the trailing seven calendar days. Challenge progress counts distinct days with any wellness check-in across the configured 90-day window. Habit consistency uses up to seven eligible calendar days since the habit was created.

The 2.0 dashboard layout, favourite food identifiers, widget portions, selected habits and sleep goal use the existing encrypted DataStore document. Missing fields get defaults. Food, saved-meal and recipe data stay in Room. Recipes store ingredient snapshots and serving count in the payload. The food diary stores scaled values as independent food entries.

Repository writes remain serialized under one mutex. Multi-row meals and restore merges use Room transactions. Widget habit completion checks current privacy and biometric settings at execution time. Daily singleton keys and habit-completion keys prevent duplicate rows.

Health Connect is an Activity-screen data source. The read layer checks Android grants on return to the screen and uses calendar-day boundaries in the deviceâ€™s time zone. The resulting summary goes directly to UI state. It does not enter repository totals, the widget pipeline or exports.

See [schema.sql](schema.sql) for the SQL contract and [security.md](security.md) for the threat model.
