# UCC SmartRoute — Group 28

UCC SmartRoute is a campus navigation project for the University of Cape Coast. It demonstrates how a weighted graph and graph algorithms can support pedestrian route finding.

The project now has two user interfaces powered by the same Java graph implementation:
- **JavaFX desktop application** for local demonstration and development.
- **Responsive browser application** served by a lightweight Java HTTP server and prepared for Docker-based deployment.

## Features

- Campus-focused interactive map using Leaflet and OpenStreetMap.
- Searchable starting point and destination selectors.
- Dijkstra shortest-path calculation using verified graph-edge weights.
- Route distance and ordered stop-by-stop directions.
- GPS route geometry where reviewed track coordinates are available.
- BFS and DFS traversal on the current campus graph.
- Separate illustrative algorithm demonstration for classroom explanation.
- Responsive browser layout for desktop and mobile screens.
- Searchable campus directory with academic, accommodation, library, health, worship, landmark and other place categories.
- GPS-based nearby-place discovery (straight-line proximity estimates are clearly labelled).
- Device-local saved places and shareable place/route links.
- Downloadable full-campus offline data package (campus directory and weighted graph) stored on the device; map imagery and live pedestrian routing still require internet.
- Visual traversal sequence for BFS, DFS and Dijkstra demonstrations.

## Important campus-data integrity note

The application currently lists 52 campus, hostel and nearby-place markers. The downloadable offline package contains these location records and the current weighted demonstration graph; it does not bundle hosted map tiles or live walking-route geometry. Their coordinates are reference points and have not all been field-verified at the pedestrian entrance.

The current `connections.csv` contains a **demonstration weighted graph** for teaching and testing Dijkstra, BFS and DFS. Its edge weights are not independently surveyed walking distances and must not be presented as verified pedestrian links. The browser's live walking directions are requested separately from the OpenStreetMap-based Valhalla pedestrian router and are rejected when the returned route is too far from either selected endpoint.

Before claiming real campus-wide navigation accuracy, the team must field-verify building entrances, pedestrian paths, junctions and walked distances, then replace demonstration graph edges with reviewed records. Do not infer a walkway from two nearby map markers.

## Requirements

- JDK 17 or newer
- Maven 3.9+
- Internet access for OpenStreetMap map tiles and Leaflet assets

## Run the desktop application

```bash
mvn clean test
mvn javafx:run
```

## Run the browser application locally

Build the project, then start the embedded Java web server:

```bash
mvn clean package
java --add-modules jdk.httpserver -cp target/ucc-smartroute-1.0.0.jar gh.ucc.smartroute.web.SmartRouteServer
```

Open `http://localhost:8080` in a browser. The server reads the same campus CSV data and calls the same Java `WeightedGraph`, Dijkstra, BFS and DFS implementations used by the desktop application.

The browser API includes:
- `GET /api/health`
- `GET /api/locations` — searchable directory metadata and categories.\n- `GET /api/offline-package` — one versioned JSON export containing all listed locations and deduplicated weighted graph edges for device-local offline use.
- `GET /api/nearby?lat=LAT&lon=LON&limit=8` — nearest listed places by straight-line distance.
- `GET /api/shortest-path?from=LOCATION_ID&to=LOCATION_ID` — Dijkstra on the demonstration weighted graph.
- `GET /api/route?from=LOCATION_ID&to=LOCATION_ID` — validated primary walking route plus any alternatives returned by the pedestrian provider.
- `GET /api/traversal?algorithm=bfs&start=LOCATION_ID`
- `GET /api/traversal?algorithm=dfs&start=LOCATION_ID`
- `GET /api/demo`

## Deployment

A Dockerfile and Render Blueprint are included:
- Push the repository to GitHub.
- In Render, create a new Blueprint deployment and select this repository.
- Review the service settings and deploy.
- Render builds the Java application into a container and starts the Java web server.
- After deployment, verify the service health endpoint at `/api/health`.

The service is configured to use Render's `PORT` environment variable. A deployment account and provider approval are required; adding these files prepares the project but does not itself publish the live site.

## Graph model

- **Vertex:** a campus place, identified by a unique ID and holding its name and geographic coordinates.
- **Weighted edge:** a verified walkable connection between two vertices. Weight is walking distance in metres.
- **Representation:** adjacency list, suitable for a sparse campus network.
- **Academic graph:** Dijkstra with a priority queue, BFS with a queue, and DFS with a stack. Current campus edge weights are demonstration data pending field verification.
- **Live walking route:** separate OpenStreetMap pedestrian routing with endpoint proximity checks; it does not treat demonstration graph edges as real walkways.

## Field data collection

Use the prepared field procedure before adding real campus data:
- [Field Collection Guide](docs/FIELD_COLLECTION_GUIDE.md)
- [Location Submission Template](docs/LOCATION_SUBMISSIONS_TEMPLATE.csv)
- [Route Submission Template](docs/ROUTE_SUBMISSIONS_TEMPLATE.csv)
- [Data Collection Notes](docs/DATA_COLLECTION.md)
- [Data Sources and Verification](docs/DATA_SOURCES_AND_VERIFICATION.md)

Only independently reviewed, verified records may be imported into the live application CSV files. Original GPS tracks and evidence photos should be retained with the project documentation.

## Data files

- `src/main/resources/data/locations.csv` — campus map markers.
- `src/main/resources/data/connections.csv` — verified pedestrian connections.
- `src/main/resources/data/route_geometry.csv` — intermediate GPS points for verified graph connections.

Connection CSV format: `from_id,to_id,distance_m`

Route geometry CSV format: `from_id,to_id,sequence,latitude,longitude`

Each graph connection is currently treated as bidirectional. Do not import one-way or restricted links until the graph model explicitly supports them.

## Team contribution workflow

1. Create a branch for each task.
2. Make focused commits.
3. Open a pull request to `main`.
4. Ask at least one teammate to review before merging.
5. Do not change campus connection data without verification.

Suggested workstreams for the 10-person team:
- Members 1–2: graph model and data structures.
- Members 3–4: shortest-path and traversal algorithms.
- Members 5–6: JavaFX and browser interfaces.
- Members 7–8: campus data collection and integration.
- Members 9–10: testing, documentation and presentation.

## Map attribution

Map display uses Leaflet and OpenStreetMap tiles. OpenStreetMap data is © OpenStreetMap contributors. See https://www.openstreetmap.org/copyright.

## Academic note

The graph algorithms are implemented in Java for this project and are used by both interfaces. Team members should understand the graph representation, edge weights, Dijkstra's priority queue, BFS queue, and DFS stack well enough to explain and demonstrate them.
