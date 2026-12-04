# Full-Campus Offline Map Package

## Decision
SmartRoute will offer one downloadable package for the complete University of Cape Coast campus coverage. It is not split into Old Site, New Site, hostels or neighbourhood downloads. The package is optional and stored on the user's device.

## Existing application architecture
- Java 17 SmartRouteServer remains the source of campus data.
- CampusDataLoader loads locations.csv and connections.csv into the existing WeightedGraph.
- WeightedGraph exposes locations and each vertex's neighbours, so the offline export can be generated from the same graph that powers Dijkstra, BFS and DFS.
- Browser UI: src/main/resources/web/index.html and app.js.
- Map rendering: MapLibre GL JS with the OpenFreeMap Liberty style; satellite mode uses Esri World Imagery.
- service-worker.js currently caches the app shell and /api/locations. It does not cache map style, vector tiles, satellite tiles or live walking routes.

## Package contents
A single versioned JSON package should contain:
1. Manifest: package ID, schema version, coverage name, data version, creation timestamp, location count, edge count and data-quality notice.
2. All campus and currently listed nearby-place records, including IDs, names, coordinates, categories, site/area labels and types.
3. Weighted graph as a deduplicated list of undirected edges (from ID, to ID, weight in metres).
4. Optional reviewed route-geometry records, only where the source CSV contains them and only with verification status.
5. Attribution and data-source notes.

The package must preserve the distinction between directory coordinates, illustrative graph weights and verified pedestrian routing data. Current graph edges are demonstration data pending field verification; they must not be presented as verified footpaths or real walking distances.

## Download and storage flow
1. Add a clearly labelled Download UCC offline package action in the existing map toolbar or campus panel.
2. Fetch one same-origin endpoint, GET /api/offline-package, generated from the live Java graph.
3. Validate the response manifest and required arrays before saving.
4. Store the package in IndexedDB under a stable key, replacing the previous package atomically only after the new package passes validation.
5. Display download status, package version, item counts, last-updated time and a Remove offline package action.
6. Expose package availability after reload and when offline. No sign-in required.
7. Keep current /api/locations online behaviour; use the saved package as fallback when network is unavailable.

## Offline behaviour
With a saved package and app shell:
- Directory, search, category filters, location markers, saved places and location-to-location graph demonstrations can work without a network.
- Dijkstra/BFS/DFS can operate against downloaded graph data in the browser, with a visible note that campus edge weights are illustrative pending field verification.
- GPS may work on supported devices/browsers, but nearby results are limited to the downloaded location set.
- Live Valhalla/OSM pedestrian routing, fresh remote map styles, vector tiles and satellite imagery are not promised offline unless a permitted offline map-data source is separately implemented.
- If no basemap tiles are available, show a clear offline map notice and retain downloaded campus markers/directory rather than implying full imagery is available.

## Map tile licensing and technical gate
The current map depends on the hosted OpenFreeMap style/vector tile service and an Esri World Imagery satellite tile endpoint. Do not bulk-download, package or retain third-party tiles for offline use until provider terms explicitly permit the use, including area, zoom levels, retention and redistribution model.

Before adding offline basemap tiles, select a provider or dataset that expressly supports offline region downloads, preserve attribution and estimate package size for the chosen campus bounds and zoom levels. Keep tile storage separate from the structured-data package so it can be replaced without changing the graph or directory format.

## Delivery stages

### Stage 1 — Offline campus data package
- Add GET /api/offline-package to SmartRouteServer, serializing existing graph locations and deduplicated neighbour edges.
- Add package schema/version validation and a client-side IndexedDB repository.
- Add download, package status, update and remove controls to the existing UI.
- Add service-worker fallback for the offline-package endpoint and preserve current app-shell update behaviour.
- Add tests for package structure, graph-edge deduplication, invalid package rejection, storage replacement and offline fallback.
- Do not change map styling or online routing behaviour in this stage.

### Stage 2 — Offline graph tools and map presentation
- Load the package when offline and use its locations for the directory and map markers.
- Implement client-side Dijkstra/BFS/DFS using downloaded adjacency data.
- Present offline graph results distinctly from live pedestrian directions.
- Ensure the map remains usable with a neutral offline background if remote style/tile requests fail.

### Stage 3 — Permitted offline basemap
- Confirm a provider/data source with explicit offline-download permission.
- Define one UCC campus bounding region and suitable zoom range.
- Download and store map resources with size estimates, progress, cancellation, integrity checks and safe replacement.
- Preserve required attribution and provide package updates.
- Test cold-start and airplane-mode behaviour on desktop and mobile.

## Acceptance criteria
- One action downloads the whole UCC coverage as one package.
- A completed package survives browser restart and remains available offline.
- Validation prevents partial/corrupt downloads from replacing a working package.
- All 52 current location records and all graph connections are represented without inventing campus data.
- Offline directory and graph demonstrations work without internet after app shell and package have been saved.
- Offline graph output is labelled as a demonstration graph, not trusted pedestrian navigation.
- Live walking directions, satellite imagery and third-party basemap tiles are clearly marked unavailable offline until Stage 3 is legally and technically supported.
- Existing online routing, map display, mobile layout and Java graph implementation continue to work unchanged.
