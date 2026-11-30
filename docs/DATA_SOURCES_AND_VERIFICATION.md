# UCC SmartRoute — Data sources and verification research

## Purpose

This note records credible sources that can help the team build a more complete UCC campus dataset. These sources are research leads, not permission to treat every mapped point or line as a verified pedestrian route.

## 1. UCC campus layout — official university source

The University of Cape Coast's official **Our Campus** page distinguishes the Southern/Old Site from the Northern/New Site. It places Atlantic Hall, Oguaa Hall and the Central Administration Block on the Old Site, and identifies the New Site near Kwaprow and Amamoma, including the main library and halls such as Valco and Casley Hayford.

Source: https://ucc.edu.gh/main/explore-ucc/our-campus

Use this source to classify proposed locations by campus area and avoid mixing similarly named facilities. The page is a general campus description, not a GPS survey.

## 2. UCC YouthMappers — recent field mapping (May 2026)

A UCC YouthMappers account describes its **Let Girls Map 2026** activity, held from 22–29 May 2026. Participants used the Every Door mobile application to collect and contribute mapping information to OpenStreetMap. On 29 May, teams walked two campus areas:
- Main Library to the University Interdenominational Church.
- Sasakawa Building, past the Science Roundabout, and back to the Main Library.

The article reports that 12 women submitted GPS traces and 10 male allies participated as active mappers. It also says the activity improved OpenStreetMap coverage along important UCC roads and buildings.

Source: https://www.youthmappers.org/post/mapping-her-way-how-ucc-youthmappers-ladies-put-their-campus-on-the-map

**Recommended action:** treat UCC YouthMappers as the strongest local lead for obtaining or validating recent campus GPS traces. The article does not itself publish the trace files or certify every route as a pedestrian-only path. Ask the chapter whether the GPX traces or resulting OSM edits can be shared and whether they cover the locations in this project.

## 3. Published UCC pedestrian-crossing study (2020)

A 2020 paper, *Gendered Perspective on Road Crossing Behaviours: A Study of University of Cape Coast Students*, describes field mapping of campus road conditions and pedestrian crossing sites. Its figures include a campus road-network map and maps of pedestrian crossing locations. The paper reports 14 pedestrian crossing sites identified during its study.

Source: https://journalofsocialsciences.org/pdf/vol3no1/CRJSSH_Vol3_No1_p_110-123.pdf

**How to use it:** it can help the team identify where road crossings matter and why route selection should account for safe crossing points. The paper's maps and 2019 fieldwork are not a current turn-by-turn route dataset and should not be converted directly into edge distances.

## 4. Official Sam Jonah Library location description

The Sam Jonah Library's official website describes its location as the Northern Campus, opposite the Shuttle Bus Station.

Source: https://library.ucc.edu.gh/about-1

This is useful for confirming the campus context of the Main Library marker. It does not provide an entrance-level GPS coordinate in the cited text.

## 5. OpenStreetMap

The 2026 UCC YouthMappers activity explicitly used OpenStreetMap as its mapping destination. The project also uses OpenStreetMap tiles as its basemap.

Website: https://www.openstreetmap.org/

When using OSM data, record the OSM object type and ID, the retrieval date, and the relevant tags. A mapped road or line must still be checked to establish whether it is walkable, open to students, and appropriate for the route being modelled. Follow OpenStreetMap's attribution and ODbL requirements when redistributing extracted data.

## 6. Evidence standard for SmartRoute

For each **vertex** (location), record:
- Stable project ID and display name.
- Latitude and longitude for the actual entrance or agreed navigation point.
- Source, date checked, and verifier.
- Whether the coordinate is field-verified, officially described, or only an approximate map reference.

For each **edge** (walkable connection), record:
- Start and end location IDs.
- Measured or trace-derived walking distance in metres.
- Evidence source (field walk, GPS trace, or validated pedestrian-network data).
- Date and person/team who checked it.
- Any restriction, unsafe crossing, gate, or access limitation.

Do not infer a pedestrian edge from straight-line distance between two markers. Do not use a vehicle road route as a pedestrian path without checking access and walkability. Do not label a route as field-verified unless the team has actually checked it.

## 7. Practical priority for the group

1. Ask UCC YouthMappers about the May 2026 GPS traces and relevant OSM edits.
2. Compare any shared traces with the project locations and campus entrances.
3. Field-check a small connected cluster of high-priority destinations first (for example, Main Library, Science Lecture Theatre, School of Business, and nearby roundabout/lecture facilities).
4. Add only checked pedestrian connections to `src/main/resources/data/connections.csv`.
5. Run `mvn clean test` and verify the resulting routes on the map.
6. Expand to the Old Site and the connecting corridor only after its pedestrian links and safe crossings are checked.

## Presentation wording

> We researched UCC's official campus layout, a published study of pedestrian crossings on campus, and a recent UCC YouthMappers mapping activity that collected GPS traces and contributed to OpenStreetMap. We use these as evidence leads, but we only add a graph edge when its pedestrian accessibility and distance have been verified. This prevents the system from presenting guessed routes as accurate navigation.
