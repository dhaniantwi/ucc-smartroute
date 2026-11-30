# UCC SmartRoute — Presentation Cheat Sheet

## 60-second project introduction

Good day. Our group is presenting UCC SmartRoute, a Java desktop prototype for campus navigation. We model places on campus as vertices in a weighted graph, and verified walkable paths as edges. Each edge stores the walking distance in metres.

We use an adjacency list to represent the graph. Dijkstra's algorithm finds a minimum-distance route, while Breadth-First Search and Depth-First Search demonstrate graph traversal. The application has a JavaFX interface and displays location markers on an interactive Leaflet/OpenStreetMap map.

We have also written automated tests for the graph operations and data loading. Our current campus connection dataset is deliberately awaiting verification, so the application does not pretend that unconfirmed paths are real. The separate Algorithm demo button uses clearly labelled illustrative data to demonstrate the algorithms.

## Live demonstration order

1. Start the app with `mvn javafx:run`.
2. Identify the map and explain that markers represent vertices.
3. Point out the From and To selectors.
4. Click **Algorithm demo**. Explain that this is a separate sample graph, not real campus route data.
5. Read the Dijkstra route and its total sample weight (300 m).
6. Compare the traversal orders:
   - BFS: Example Gate -> Example Lecture Block -> Example Library -> Example Student Centre.
   - DFS: Example Gate -> Example Lecture Block -> Example Student Centre -> Example Library.
7. Explain that BFS uses a queue and DFS uses a stack. Their different visiting orders make the distinction visible.
8. If asked, select two live campus markers and click **Find shortest route**. Explain that no route is returned because no pedestrian edges have yet been verified.
9. Mention that `mvn clean test` runs the automated tests.

## Essential definitions

- **Graph:** a collection of vertices connected by edges.
- **Vertex (node):** a location represented in the system.
- **Edge:** a connection between two vertices.
- **Weighted graph:** a graph where each edge has a value; here, distance in metres.
- **Adjacency list:** a structure that stores each vertex and its directly connected neighbours.
- **Path:** a sequence of connected vertices.
- **Shortest path:** the path with the smallest sum of edge weights.
- **Queue:** first in, first out (FIFO); used by BFS.
- **Stack:** last in, first out (LIFO); used by DFS.
- **Priority queue:** removes the entry with the smallest priority; used by Dijkstra.

## Likely lecturer questions

**1. Why is this a graph problem?**  
Campus places are connected by walkable paths. A graph naturally models locations and their connections.

**2. Why is the graph weighted?**  
Walking paths have different lengths. We use distance as the edge weight so route totals can be compared.

**3. Why Dijkstra?**  
All our intended distance weights are positive, and Dijkstra finds a minimum-total-weight route.

**4. Why an adjacency list?**  
A campus network is sparse: each place connects to only a few nearby places. An adjacency list stores those actual connections without allocating space for every possible pair.

**5. How does Dijkstra work?**  
It starts the source at distance zero, repeatedly processes the closest known unprocessed vertex using a priority queue, relaxes its neighbours, and reconstructs the route using predecessor records.

**6. What is BFS?**  
BFS uses a queue and explores neighbours level by level. It finds the fewest-edge path in an unweighted graph, but not necessarily the shortest distance in a weighted graph.

**7. What is DFS?**  
DFS uses a stack (or recursion) and explores one branch deeply before backtracking.

**8. What is the difference between BFS and DFS?**  
BFS explores breadth-first using a queue; DFS explores depth-first using a stack. Their traversal orders depend on the graph's connections and neighbour order.

**9. What is the time complexity of Dijkstra here?**  
With an adjacency list and a binary-heap priority queue, approximately O((V+E) log V), where V is the number of vertices and E is the number of edges.

**10. Why does the live map not show a route yet?**  
A marker only identifies a place. It does not prove a walkable connection. The team must verify the path and distance before entering an edge.

**11. Why is the algorithm demo separate?**  
It allows us to demonstrate and test the algorithms without inserting fictional paths into the real campus dataset.

**12. What are the limitations?**  
The campus location and pedestrian-connection dataset is incomplete. The current route display also joins endpoints with straight segments rather than detailed walkway geometry.

## If you do not know an answer

Do not guess. Explain what the current implementation does, distinguish implemented features from future improvements, and be honest about data that has not yet been verified.
