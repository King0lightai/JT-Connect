# Conference pack format

A conference pack is one JSON file that describes an event. The app ships with
`app/src/main/assets/conference.json` (JobTread Connect 2027). Anyone can load a different pack
from **More → Load a conference pack**, with no rebuild. Use it for an updated schedule or a
completely different conference.

Your notes, stars, ratings, people and action items are keyed by the pack's `id` plus each
session's `id`. Loading an updated pack with the same ids keeps everything attached.

```json
{
  "format": 1,
  "id": "jobtread-connect-2027",
  "name": "JobTread Connect 2027",
  "shortName": "Connect 2027",
  "organizer": "JobTread",
  "location": "Addison, TX (Dallas)",
  "venue": "Renaissance Dallas Addison Hotel",
  "address": "15201 Dallas Pkwy, Addison, TX 75001",
  "timezone": "America/Chicago",
  "startDate": "2027-01-12",
  "endDate": "2027-01-15",
  "website": "https://www.jobtread.com/connect",
  "scheduleUrl": "https://www.jobtread.com/connect/schedule",
  "source": "Where this data came from (shown in the app)",
  "info": [
    { "title": "Conference hotel", "body": "Free text. Line breaks with \\n." }
  ],
  "tracks": [
    { "id": "financial", "name": "Financial", "description": "Shown as the track's meaning." }
  ],
  "sessions": [
    {
      "id": "quickbooks-online-integration",
      "day": "2027-01-13",
      "start": "11:00",
      "end": "12:00",
      "block": "Education Sessions",
      "title": "QuickBooks Online Integration",
      "location": "Main Stage",
      "mapUrl": "https://example.com/map.png",
      "tracks": ["financial"],
      "speakers": [ { "name": "Penny Lane Crull", "role": "CFO, Penny Lane U" } ],
      "description": "Plain text."
    }
  ]
}
```

| Field | Required | Notes |
|---|---|---|
| `format` | no | Pack format version. The app refuses packs newer than it understands. |
| `id` | yes | Stable. Change it only for a different event. |
| `name` | yes | |
| `timezone` | no | IANA name. Times are wall-clock at the venue; reminders and "now" use this. |
| `sessions[].id` | yes | Stable and unique. Changing it detaches the attendee's notes from that session. |
| `sessions[].day/start/end` | yes | `YYYY-MM-DD`, `HH:mm` 24-hour. |
| `sessions[].block` | no | `General` (meals, parties), `Keynote`, or a block name like `Education Sessions`. Keynote, Education and Panel blocks count toward CEU hours. Sessions in a non-General block are treated as "pick one" choices for overlap warnings. |
| `sessions[].tracks` | no | Track ids from `tracks`. |
| everything else | no | Shown when present. |

## Making a pack

- **JobTread Connect, new year:** `tools/scrape_jobtread_schedule.py` turns the public schedule page into a pack.
- **Any other event:** write the JSON by hand or from a spreadsheet export, then load it in the app to validate.
  A pack that doesn't parse is rejected with the reason; the current one stays active.
