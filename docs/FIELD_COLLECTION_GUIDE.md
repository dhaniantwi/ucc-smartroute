# UCC SmartRoute — Field Collection Guide

## Purpose

This guide prepares Group 28 to collect real campus location coordinates and pedestrian-route distances. Complete the field exercise before adding new campus data to the live application.

**Important:** Do not invent coordinates, distances, paths, or access permissions. A submitted observation is not automatically verified.

## 1. What to bring

- A charged smartphone with Location/GPS enabled.
- A GPS tracking application that can record and export a walking track as GPX (or another agreed track format).
- Google Maps or OpenStreetMap for identifying places and checking names.
- This guide and the two CSV templates in this folder.
- A power bank if available.

Ask the group to use the same distance unit (metres) and record the date and collector for every observation.

## 2. Collecting a location (graph vertex)

For each destination:

1. Find the actual building or facility, not just its label on a map.
2. Identify the main pedestrian entrance that students normally use.
3. Stand safely at that entrance and allow the phone's GPS position to settle.
4. Record latitude and longitude in decimal degrees. Keep at least 5–6 decimal places where the phone provides them.
5. Record the exact name displayed on the building/sign and the project's agreed display name.
6. Take a clear photo of the building entrance or identifying sign. Avoid photographing identifiable people unless they have agreed.
7. Record who collected it, the date/time, and any uncertainty.

Do not use a car-park entrance, roof centre, building centroid, or a random point near the building as a substitute for the pedestrian entrance. If the entrance cannot be identified, mark the submission as needing review.

## 3. Collecting a pedestrian connection (graph edge)

A connection means a path that a student can actually walk between two recorded locations.

1. Start a GPS track recording before leaving the first location.
2. Record the exact start location ID.
3. Walk the actual pedestrian path to the destination. Stay on paths students are permitted to use.
4. Do not cut across lawns, fenced areas, buildings, restricted areas, or unsafe roads just to shorten the route.
5. Stop the track only after reaching the destination entrance or agreed navigation point.
6. Record the GPS track's distance in metres, the date, collector, and any access or crossing issue.
7. Save/export the GPS track (GPX preferred) and name it using the route ID, e.g. `R001.gpx`.
8. Take optional photos of important junctions, crossings, gates, or path conditions. Do not take photos of people without permission.

### Segment routes at junctions

For better routing, record junctions and meaningful decision points as locations too. Split a long walk into segments where a user could choose a different direction. This helps the graph represent the actual network rather than only a few building-to-building links.

### Distance rules

- Use the GPS track's walked distance, not the straight-line distance between two pins.
- Do not use a driving distance as a walking distance.
- If GPS signal is poor, the route is blocked, or the tracking app gives an implausible result, mark it for re-measurement.
- If a route can only be walked in one direction due to gates or restrictions, record that clearly. The current application loader treats each connection as bidirectional, so **one-way or time-restricted links must not be added to the current CSV until the graph model supports them**. The existing graph connections are demonstration data until independently verified.
- If two collectors measure the same segment, retain both readings and investigate large differences before approving one value.

## 4. Evidence and file naming

Create a shared folder for the field exercise with these subfolders:

- `locations/` — entrance/sign photos.
- `tracks/` — GPX or other exported GPS tracks.
- `junctions/` — optional photos of crossings, gates, and path conditions.

Suggested names:
- Location photo: `LOC_main-library_entrance_YYYYMMDD.jpg`
- Track: `R001_main-library_to_llt_YYYYMMDD.gpx`
- Junction photo: `JUNC_science-roundabout_YYYYMMDD.jpg`

Keep original GPS exports. Do not edit the original evidence files.

## 5. Verification workflow

Every submission starts as **pending**.

A reviewer who did not collect the item should check:
- The location ID/name is correct and unique.
- The coordinate is at the intended pedestrian entrance.
- The route track connects the stated start and end.
- The path is pedestrian-accessible and not restricted.
- The recorded distance is the walked track distance.
- Any gate, road crossing, or one-way restriction is documented.
- Supporting photos/tracks exist and filenames are recorded.

Use these statuses in the collection sheet:
- `pending` — submitted, not reviewed.
- `needs_recheck` — evidence incomplete, GPS unreliable, or a discrepancy exists.
- `verified` — independently reviewed and approved for project use.
- `rejected` — incorrect, unsafe, inaccessible, or unsupported.

Only **verified** locations and connections may be copied into the application's live CSV files.

## 6. Tomorrow's recommended field order

Start with one connected New Site cluster rather than trying to cover the entire campus at once:

1. Sam Jonah Library entrance.
2. Science Roundabout and any useful pedestrian junctions.
3. LLT entrance.
4. Sasakawa Building entrance.
5. School of Business entrance.
6. New Examination Centre entrance.

Walk and record each actual segment between adjacent points. The order is a suggested collection plan, not a claim that every pair is directly connected. Confirm paths on the ground.

After the New Site cluster, collect Old Site locations and the connecting corridor only if the group has enough time and can safely verify the paths.

## 7. Importing verified data into SmartRoute

The current application expects:

### Locations
`src/main/resources/data/locations.csv`

Header:
`id,name,latitude,longitude`

Add only verified entrance coordinates. IDs must be unique and stable.

### Connections
`src/main/resources/data/connections.csv`

Header:
`from_id,to_id,distance_m`

Add one row for each verified, bidirectional pedestrian segment. Both IDs must exist in the locations file. Distance must be a positive number of metres.

Keep the collection register and evidence files as the audit record. Do not put unreviewed submissions into the live application files.

After importing:
1. Run `mvn clean test`.
2. Run `mvn javafx:run`.
3. Check that the route appears in the correct place and follows the GPS geometry where supplied; confirm any straight fallback segments are clearly identified.
4. Confirm the route distance and endpoints against the evidence.

## 8. Current prototype limitation

The live browser route uses the external OpenStreetMap pedestrian router to draw its returned path geometry. The Dijkstra/BFS/DFS graph remains a separate classroom demonstration until its edges are replaced with verified field measurements.

The current graph also treats edges as bidirectional. Do not import one-way or restricted paths until this behaviour is changed and tested.

## 9. Field safety

Work in pairs or small groups, use public pedestrian paths, obey campus rules, and do not enter restricted buildings or areas. Do not cross roads unsafely to complete a track. Stop collection if weather, traffic, or other conditions make the route unsafe.
