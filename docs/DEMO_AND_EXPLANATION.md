# UCC SmartRoute — Demo and Presentation Guide

## 1. Project overview

UCC SmartRoute is a Java desktop prototype that demonstrates how a university campus can be represented as a weighted graph and how graph algorithms can help find routes between places.

The application uses:
- Java 17 for the application logic.
- JavaFX for the desktop interface.
- Leaflet and OpenStreetMap for the interactive campus map.
- CSV files for campus locations and walking connections.
- JUnit 5 for automated tests.

## 2. Explain the graph in simple terms

Imagine every destination on campus as a **vertex** (also called a node). Examples include a lecture theatre, library, hall or gate.

A **weighted edge** is a walkable connection between two vertices. Its weight is the walking distance in metres.

The project uses an **adjacency list**. For each location, the program stores the locations directly connected to it. This is a good fit for a campus because each building connects to only a small number of nearby places, rather than to every building.

The graph is currently undirected: if a verified path connects A to B, the same connection is available from B to A. If the team later identifies one-way paths, the model can be extended.

## 3. Algorithms implemented

### Dijkstra's shortest-path algorithm

Purpose: find the route with the smallest total distance when all edge weights are positive.

How this implementation works:
1. Set the starting location's distance to 0 and all other distances to infinity.
2. Put the start location into a priority queue.
3. Repeatedly remove the location with the smallest known distance.
4. Check each connected neighbour and calculate a possible new distance.
5. If the new distance is shorter, update that neighbour's distance and remember the previous location.
6. Continue until the destination is reached or no reachable locations remain.
7. Reconstruct the route by following the saved previous locations backwards.

The priority queue makes it efficient to select the next closest location. With an adjacency-list graph and a binary-heap priority queue, the usual time complexity is approximately O((V + E) log V), where V is the number of vertices and E is the number of edges.

### Breadth-First Search (BFS)

BFS explores a graph level by level. It uses a queue (first in, first out). It is useful for exploring reachable locations by number of connections. In this project, BFS is a traversal demonstration; it does not calculate the shortest distance when edges have different weights.

### Depth-First Search (DFS)

DFS explores as far as possible along one branch before backtracking. This implementation uses a stack. It is useful for exploring the structure and connectivity of the graph.

### What the illustrative demo should show

The separate sample graph is deliberately arranged so BFS and DFS have visibly different traversal orders:
- Dijkstra shortest path: Example Gate -> Example Library -> Example Lecture Block -> Example Student Centre (300 m).
- BFS: Example Gate -> Example Lecture Block -> Example Library -> Example Student Centre.
- DFS: Example Gate -> Example Lecture Block -> Example Student Centre -> Example Library.

These are traversal orders for the illustrative graph only, not real UCC walking routes. The order depends on the order in which neighbours are stored in the adjacency list.

## 4. Important distinction: map markers versus graph connections

A marker on the map is a vertex with a geographic coordinate. A marker does not automatically mean that a verified pedestrian path connects it to another marker.

The application deliberately keeps the connections CSV empty until walking paths and distances are checked. This prevents the application from drawing misleading routes or presenting guessed distances as facts.

The location verification register in `docs/LOCATION_VERIFICATION.csv` records proposed places and the evidence status of their coordinates. Some entries are third-party map references, not confirmed entrance coordinates. They must not be described as field-verified.

## 5. How to demonstrate the application

1. Run `mvn clean test` and show that the automated tests pass.
2. Run `mvn javafx:run` to open the desktop application.
3. Point out the map and the location markers currently loaded from `locations.csv`.
4. Select a starting point and destination.
5. Click **Find shortest route**. With no verified campus edges yet, the app should explain that no verified pedestrian route is available. This is intentional, not a software failure.
6. Click **Show BFS** and **Show DFS**. Explain that traversal only visits locations connected by graph edges. With the live campus edge file still empty, each traversal currently visits only its starting vertex.
7. Click **Algorithm demo** to run Dijkstra, BFS and DFS on a separate illustrative sample graph. The report is clearly labelled as sample data only; it does not add invented paths to the UCC map or campus dataset.
8. Explain that the graph algorithms are also covered by automated tests.

## 6. Test coverage

The automated tests cover:
- Finding a shortest path in a weighted graph.
- Reporting an unreachable destination.
- Breadth-first traversal.
- Depth-first traversal.
- Bidirectional connections.
- Rejecting invalid edge distances.
- Loading the campus CSV data and checking that unverified connections have not been added.
- Generating the separate illustrative algorithm demonstration, checking its distinct traversal orders, and ensuring it is labelled as sample data.

## 7. Current limitations and next development steps

Current prototype limitations:
- The campus dataset is not yet complete.
- Some map coordinates are third-party place references and still need entrance-level verification.
- The pedestrian connections file is intentionally empty.
- Each current graph edge stores only a distance, not the detailed GPS geometry of the walkway. If edges are added, the current map draws straight segments between location markers; those segments may not follow bends in the actual footpath. A later enhancement should store intermediate path coordinates (or model path junctions as graph vertices) before presenting the line as a precise walking trail.
- Consequently, real campus route drawing is not yet demonstrated by the live dataset.

Next steps, in order:
1. Confirm the exact entrance coordinates for the remaining key buildings.
2. Walk or otherwise verify pedestrian links between selected locations.
3. Record the measured/verified distance for each link in metres.
4. Add only verified links to `connections.csv`.
5. Run `mvn clean test`, then launch the application and check the route on the map.
6. Add screenshots of the running app and test results to the project report.

## 8. Likely presentation questions

**Why did you choose a graph?**  
A campus is naturally represented as places connected by walkable paths. Graphs model both the places and their relationships.

**Why use a weighted graph?**  
Different paths have different lengths. The weight stores the distance so route totals can be compared.

**Why Dijkstra?**  
The project uses positive distance weights and needs the minimum-distance route. Dijkstra is designed for this problem.

**Why use an adjacency list?**  
A campus graph is sparse: a building connects to a few nearby places, not every building. An adjacency list stores only existing connections.

**What is the difference between BFS and DFS?**  
BFS uses a queue and explores level by level. DFS uses a stack and explores deeply before backtracking. Their traversal order can differ based on graph structure and neighbour insertion order.

**Does BFS find the shortest route?**  
It finds a path with the fewest edges in an unweighted graph. It does not guarantee the minimum walking distance when edge weights differ.

**Why are there no routes displayed yet?**  
The team has not completed verification of the actual pedestrian paths and distances. The program avoids inventing connections.

**What is the difference between a vertex and an edge in this application?**  
A vertex is a campus location. An edge is a verified walkable path connecting two locations, with its distance as the weight.

## 9. Run commands

From the project folder:

```powershell
mvn clean test
mvn javafx:run
```

Java 17 and Maven must be available on the machine.
