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

See [schema.sql](schema.sql) for the SQL contract and [security.md](security.md) for the threat model.
