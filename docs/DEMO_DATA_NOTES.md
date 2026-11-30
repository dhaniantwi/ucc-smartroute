# UCC SmartRoute demonstration dataset

## Purpose

This 40-location dataset is a presentation/demo dataset for Group 28. It gives the Java weighted graph enough vertices and weighted edges to demonstrate Dijkstra shortest paths, BFS, DFS, and location search across the two UCC campus areas.

## Important accuracy notice

**This is not a verified navigation dataset.** The names are drawn from publicly available UCC material and campus landmark references, but this does not mean every location name, current building status, entrance, or map position has been field-verified.

Only the three original coordinates already present in the project were retained unchanged:
- Large Lecture Theatre (LLT)
- New Examination Centre
- Old Library Parking Lot

The other coordinates are approximate demonstration placements arranged to create a readable campus-style map. The 75 weighted connections are a logical illustrative graph, not measured pedestrian paths or distances. Dijkstra uses these demonstration weights to choose an ordered sequence of campus points. The browser server then asks the Valhalla pedestrian router (using OpenStreetMap data) for a walkable map shape through those points. If the public routing service cannot find a pedestrian route, SmartRoute reports that failure and draws no fabricated straight line.

**This improves the route geometry but does not make the campus dataset verified.** The demonstration coordinates can snap to nearby mapped paths, and that snap may not correspond to a building entrance or the route a UCC student should take. The app must continue to warn that the campus points and Dijkstra graph weights are illustrative. The public Valhalla demo service is rate-limited and is suitable for development/presentation testing, not guaranteed production hosting.


## First Northern Campus map-reference update (November 2026)

The following five entries have been replaced with publicly published map-feature coordinates. These are **reference points**, not surveyed pedestrian entrances. Their status is therefore provisional, and the team must confirm each point on site before presenting it as a usable navigation endpoint.

| Location | Latitude | Longitude | Source / evidence |
|---|---:|---:|---|
| Sam Jonah Library | 5.116560 | -1.290930 | OpenStreetMap building feature, way 441638613 |
| LLT | 5.117040 | -1.291420 | OpenStreetMap building feature, way 441635375 |
| SWLT | 5.117820 | -1.298330 | OpenStreetMap mapped school point, node 11969561269 |
| NLT | 5.122110 | -1.295780 | OpenStreetMap building feature, way 956538226 |
| Science Market | 5.115120 | -1.292610 | Overture Maps place record; published confidence 0.68 |

Source URLs and per-location caveats are recorded in `src/main/resources/data/location_sources.csv`. The map-feature coordinate may represent a building centroid or mapped feature point; it must not be described as a door, entrance, or exact point where a student should stand. In particular, the SWLT and NLT records should be visually checked against the campus before field use.

The remaining 35 location coordinates are still illustrative. The 75 edges in `connections.csv` also remain invented demonstration weights, not surveyed walking links. The pedestrian router now routes directly between the two selected coordinates and checks the returned geometry's endpoint offsets; it does not use those unverified graph edges to force real walking directions.

## Areas represented

- Northern / New Site: Sam Jonah Library, Science Market, lecture theatres, academic buildings, halls, gardens, worship facilities and student services.
- Southern / Old Site: University Hospital, halls, Old Library, Assembly Hall, Sports Complex, University Press and nearby facilities.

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

Names and areas are subject to confirmation against current university information. The public sources do not establish the demonstration coordinates or edge weights.


## Pedestrian route geometry implementation

- Route geometry is requested from the public FOSSGIS Valhalla demo endpoint using the pedestrian costing profile and OpenStreetMap data.
- Dijkstra still runs in the Java weighted graph and supplies the ordered demonstration waypoints.
- The route response uses Valhalla's encoded polyline6 geometry and pedestrian maneuver instructions.
- If the routing service cannot find a pedestrian route, the app reports the failure. There is deliberately no straight-line or decorative-curve fallback.
- Public service documentation: https://valhalla.github.io/valhalla/start/introduction/ and https://valhalla.github.io/valhalla/api/route/api-reference/.
- Retain OpenStreetMap attribution when changing map providers.
