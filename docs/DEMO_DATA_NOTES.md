# UCC SmartRoute demonstration dataset

## Purpose

This 52-location dataset is a presentation/demo dataset for Group 28. It gives the Java weighted graph enough vertices and weighted edges to demonstrate Dijkstra shortest paths, BFS, DFS, and location search across the two UCC campus areas.

## Important accuracy notice

**This is not a verified navigation dataset.** The names are drawn from publicly available UCC material and campus landmark references, but this does not mean every location name, current building status, entrance, or map position has been field-verified.

The three original coordinates retained unchanged from the earlier project dataset are:
- Large Lecture Theatre (LLT)
- New Examination Centre
- Old Library Parking Lot

The remaining locations were initially assigned approximate demonstration placements. UCC West Gate was added as a provisional Old Site entrance reference using a published third-party mapped coordinate; its exact gate/pedestrian access point still needs an on-site check. Two map-reference passes have now replaced 18 locations with publicly published OSM or Overture feature/place coordinates; SWLT has since been updated using the coordinate supplied by the project user. Those are reference points, not surveyed pedestrian entrances. The 11 added off-campus points are mapped reference points and remain provisional. The other 21 campus coordinates remain illustrative. The 87 weighted connections are still a logical illustrative graph, not measured pedestrian paths or distances.

The browser's pedestrian router uses OpenStreetMap-based Valhalla geometry. In the current main-branch implementation, Dijkstra's ordered demonstration waypoints are still passed into the router. The browser pedestrian router routes directly between the two selected endpoints and checks endpoint offsets. BFS, DFS and Dijkstra remain demonstrations over the separate illustrative graph. Do not describe the displayed routes as verified campus directions until locations and pedestrian entrances have been field-checked.

**A mapped feature point is not a building entrance.** A route may fail, snap to an unsuitable path, or stop away from the place a student would actually enter. The public Valhalla demo service is rate-limited and is suitable for development/presentation testing, not guaranteed production hosting.

## Map-reference updates (November 2026)

The following 20 campus locations now use published map-feature/place coordinates or a user-confirmed map pin. Every entry remains **provisional** and must be checked against the campus and the actual pedestrian entrance before it is used as a real navigation endpoint.

| Location | Latitude | Longitude | Source / evidence |
|---|---:|---:|---|
| Sam Jonah Library | 5.116560 | -1.290930 | OSM building feature, way 441638613 |
| LLT | 5.117040 | -1.291420 | OSM building feature, way 441635375 |
| Science Market | 5.115120 | -1.292610 | Overture Maps place record; published confidence 0.68 |
| SWLT | 5.1181932 | -1.2981741 | User-provided exact map pin (replaces earlier OSM point) |
| NLT | 5.122110 | -1.295780 | OSM building feature, way 956538226 |
| CALC | 5.119520 | -1.292340 | OSM building feature, way 441629165 |
| Auditorium 900 | 5.119430 | -1.292070 | OSM conference-centre point, node 12269841275 |
| School of Business | 5.120810 | -1.294970 | OSM college point, node 11953683069 |
| Science Gardens | 5.116780 | -1.294220 | Overture Maps place record; published confidence 0.65 |
| Amissah-Arthur Language Centre | 5.119160 | -1.294800 | OSM building feature, way 442833346 |
| Casely Hayford Hall (Casford) | 5.116700 | -1.284240 | OSM hostel point, node 4714336300 |
| Kwame Nkrumah Hall | 5.116260 | -1.280570 | OSM hostel point, node 4714336297 |
| Valco Hall | 5.115880 | -1.282500 | OSM hostel point, node 4714336298 |
| University Hospital | 5.105180 | -1.282840 | OSM hospital building feature, way 786198572 |
| Adehye Hall | 5.105360 | -1.286190 | OSM hostel/building feature, way 422309522 |
| Oguaa Hall | 5.104150 | -1.286370 | OSM building feature, way 441626764 |
| UCC Sports Complex | 5.103560 | -1.282640 | OSM mapped park point, node 12169613793 |
| University Press | 5.104730 | -1.284960 | OSM building feature for UCC Printing Press, way 528970217 |
| Old Library Parking Lot | 5.104450 | -1.283930 | OSM parking point, node 5484515306 |
| UCC West Gate (Old Site Main Entrance) | 5.101478 | -1.2842199 | Third-party mapped UCC West Gate point; provisional, not a surveyed entrance |

Source URLs, coordinate types, statuses, and caveats are recorded in `src/main/resources/data/location_sources.csv`. The SWLT coordinate was supplied directly by the project user and is recorded as a user-confirmed map pin, not as a field-surveyed entrance. OSM feature coordinates may represent a building feature or mapped point; they must not be described as doors, entrances, or exact standing positions. Overture confidence describes the source record's confidence that a place exists, not the accuracy of an entrance coordinate.

The remaining 21 campus coordinates are still illustrative. The 87 edges in `connections.csv` also remain invented demonstration weights, not surveyed walking links. The West Gate-to-Sports Complex connection is an illustrative graph edge, not a measured pedestrian path.

## Areas represented

- Nearby communities: Kwaprow and Apewosika are represented by locality reference points. Amamoma is represented through its community centre and mapped hostel points.
- Off-campus student hostels: White Hostel, Jodok Hostel, Juliborn Hostel, Florence Hostel, Haroderb Hostel and Ayensu Plaza Hostel.
- Nearby landmarks: Amamoma Community Centre, Old Site Shuttle Station and Kwaprow Park.
- Northern / New Site: Sam Jonah Library, Science Market, lecture theatres, academic buildings, halls, gardens, worship facilities and student services.
- Southern / Old Site: University Hospital, halls, Old Library, Assembly Hall, Sports Complex, University Press and nearby facilities.

The UCC campus overview identifies the Northern Campus/New Site near Kwaprow and Amamoma and lists Casley Hayford Hall, Kwame Nkrumah Hall, Valco Hall, the science complex, gardens and main library among its facilities. It identifies Central Administration, Adehye Hall, Atlantic Hall, Oguaa Hall and the University Hospital with the Southern/Old Site. The dataset now contains 52 vertices and 87 weighted connections. Off-campus hostels, neighbourhood points and town landmarks can be selected as route origins or destinations. Their added graph edges are illustrative teaching weights, not surveyed walking distances. The dataset still requires a site-by-site review. Atlantic Hall, Old Library, Assembly Hall and Old Administration remain approximate because I did not find a sufficiently reliable matching coordinate record for them in this pass.

## Map navigation extent update (December 2026)

The browser map now fits the full set of New Site and Old Site references with a wider pan boundary around the outermost markers. The extra boundary is intentional: it lets users pan around the approach roads and gate area instead of being clamped to the tight rectangle around the pins. The initial view is slightly wider and less tilted to make the north-to-south campus extent easier to understand. This is a camera/panning improvement; it does not certify the underlying location coordinates or route network.

## Replacing demo data with verified data

When the team collects field data:
1. Confirm the official/current place name and its main pedestrian entrance.
2. Record GPS latitude and longitude at that entrance.
3. Walk the actual pedestrian route and record junctions/waypoints.
4. Replace the corresponding demonstration edge(s) in `connections.csv` with measured route distances.
5. Add intermediate coordinates to `route_geometry.csv` where needed.
6. Have another team member review the entry and evidence before marking it verified.
7. Only after verification should the app distinguish that data from the demo network.

## Public references used for place-name discovery

- UCC campus overview: https://ucc.edu.gh/main/explore-ucc/our-campus
- UCC Sam Jonah Library: https://library.ucc.edu.gh/about-1
- UCC satellite libraries and their host buildings: https://library.ucc.edu.gh/Libraries
- Publicly available UCC 2026–2027 prospectus listing campus landmarks and lecture theatres: https://www.scribd.com/document/1074555742/Ucc-Prospectus-2026-2027-Super-Od
- UCC campus map reproduced in a UCC repository thesis appendix: https://ir.ucc.edu.gh/xmlui/bitstream/handle/123456789/11144/TWUMASI%202021.pdf?isAllowed=y&sequence=1#page=487
- Mapcarta pages based on OpenStreetMap are listed individually in `src/main/resources/data/location_sources.csv`.
- Science Market and Science Gardens Overture Maps records: https://exploreghanaguide.com/directory/training/cape-coast/science-market and https://exploreghanaguide.com/directory/event-venues/cape-coast/science-gardens

Names and areas are subject to confirmation against current university information. Public references do not establish the demonstration edge weights.

## Pedestrian route geometry implementation

- Route geometry is requested from the public FOSSGIS Valhalla demo endpoint using the pedestrian costing profile and OpenStreetMap data.
- The current browser implementation requests a pedestrian route directly between the selected start and destination. The weighted graph remains separate and is used for Dijkstra/BFS/DFS demonstrations.
- The router validates returned geometry against the selected endpoints and returns an error rather than drawing a fabricated route when it cannot find a trustworthy mapped path.
- The route response uses Valhalla's encoded polyline6 geometry and pedestrian maneuver instructions.
- If the routing service cannot find a pedestrian route, the app reports the failure. There is deliberately no straight-line or decorative-curve fallback.
- Public service documentation: https://valhalla.github.io/valhalla/start/introduction/ and https://valhalla.github.io/valhalla/api/route/api-reference/.
- Retain OpenStreetMap attribution when changing map providers.
