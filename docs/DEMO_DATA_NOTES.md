# UCC SmartRoute demonstration dataset

## Purpose

This 40-location dataset is a presentation/demo dataset for Group 28. It gives the Java weighted graph enough vertices and weighted edges to demonstrate Dijkstra shortest paths, BFS, DFS, and location search across the two UCC campus areas.

## Important accuracy notice

**This is not a verified navigation dataset.** The names are drawn from publicly available UCC material and campus landmark references, but this does not mean every location name, current building status, entrance, or map position has been field-verified.

Only the three original coordinates already present in the project were retained unchanged:
- Large Lecture Theatre (LLT)
- New Examination Centre
- Old Library Parking Lot

The other coordinates are approximate demonstration placements arranged to create a readable campus-style map. The 75 weighted connections are a logical illustrative graph, not measured pedestrian paths or distances. The app must continue to label every calculated route and distance as a demonstration simulation and must not present them as reliable walking directions.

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
