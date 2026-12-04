# FairTrack reference review

Reviewed [FairTrack at a932c68](https://github.com/daonware-it/FairTrack/tree/a932c68), including its README, home and food diary screenshots, navigation destinations, WaterWidget, Room migrations, and Gradle dependency catalog. FairTrack uses Kotlin, Compose, Room, Hilt, WorkManager, Retrofit and Glance. The reference snapshot declares Glance 1.1.1 and Android API 24 as its minimum.

| Area | FairTrack reference | VitaSync 2.0 response |
|---|---|---|
| First screen | Date controls, a calorie ring and separate macro progress | Keep the familiar date controls and give remaining calories a prominent place, with direct water and weight actions and configurable wellness summaries |
| Food diary | Meal categories, search, recent items, favourites, named portions and dishes | Preserve the Indian starter list and meal snapshots. Add searchable recent and favourite foods, estimated serving conversions and past-meal copying |
| Visual identity | Neutral surfaces and functional, nutritional charts | Keep VitaSync’s forest, sage and lavender palette, with compact summary panels and chart selection |
| Widgets | Two calorie formats and a direct-add hydration widget with shared data | Keep VitaSync’s overview, water and weight widgets, with theme-aware rendering and configurable hydration amounts |
| Storage and privacy | Offline-first Room, optional food lookups and diary export/import | Keep Keystore-backed authenticated record encryption, screenshot protection and biometric widget gating |
| Wellness scope | Nutrition, weight, water and fasting | Keep VitaSync’s wellness, mood, sleep, habit, cycle and journal tracking, plus its browser-local companion |

FairTrack’s [source-available license](https://github.com/daonware-it/FairTrack/blob/a932c68/LICENSE) requires attribution and retention of its license when redistributing copies or derivatives. This upgrade uses FairTrack as a design and engineering reference. VitaSync’s UI, code, screenshots and food list were authored independently.

The original recipe-style Indian food figures are illustrative estimates, not a licensed composition-table import. Reference examples for standard foods come from [USDA FoodData Central](https://fdc.nal.usda.gov/), with rounded values per 100 g. Household serving weights and volume conversions are marked approximate. Weighed portions and package labels remain useful for individual entries.
