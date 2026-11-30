const byId = id => document.getElementById(id);
const fromSelect = byId("from");
const toSelect = byId("to");
const algorithmStart = byId("algorithm-start");
const locationOptions = byId("campus-location-options");
let campusLocations = [];
let routeLayer = null;
let markerLayer = null;
let map = null;

function escapeHtml(value) {
  return String(value).replace(/[&<>"']/g, character => ({
    "&":"&amp;", "<":"&lt;", ">":"&gt;", '"':"&quot;", "'":"&#39;"
  }[character]));
}
function setNotice(message) { byId("map-notice").textContent = message; }
function setError(message) { byId("form-error").textContent = message || ""; }
function fillLocations(locations) {
  locationOptions.innerHTML = "";
  locations.forEach(location => {
    const option = document.createElement("option");
    option.value = location.name;
    locationOptions.appendChild(option);
  });
}
function selectedLocationId(input) {
  const value = input.value.trim().toLowerCase();
  const match = campusLocations.find(location =>
    location.name.toLowerCase() === value || location.id.toLowerCase() === value);
  return match ? match.id : "";
}
function initMap() {
  map = L.map("map", {zoomControl:true, minZoom:13, maxZoom:20, maxBoundsViscosity:.9, scrollWheelZoom:true})
    .setView([5.1128,-1.2888],14);
  L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
    minZoom:13,maxZoom:20,attribution:'&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
  }).addTo(map);
  markerLayer = L.layerGroup().addTo(map);
}
function showCampusLocations() {
  markerLayer.clearLayers();
  campusLocations.forEach(location => L.marker([location.latitude,location.longitude])
    .bindPopup("<strong>"+escapeHtml(location.name)+"</strong>").addTo(markerLayer));
  if (campusLocations.length) {
    const bounds = L.latLngBounds(campusLocations.map(location => [location.latitude,location.longitude]));
    map.setMaxBounds(bounds.pad(.55));
    map.fitBounds(bounds.pad(.2),{maxZoom:16});
  }
}
function clearRoute() {
  if (routeLayer) map.removeLayer(routeLayer);
  routeLayer = null;
}
function drawRoute(points) {
  clearRoute();
  if (!points || !points.length) return;
  routeLayer = L.polyline(points,{color:"#145dcc",weight:6,opacity:.95,lineCap:"round",lineJoin:"round"}).addTo(map);
  if (points.length === 1) map.setView(points[0],17);
  else map.fitBounds(routeLayer.getBounds().pad(.2),{maxZoom:18});
}
function showRouteDetails(data) {
  byId("route-empty").classList.add("hidden");
  byId("route-result").classList.remove("hidden");
  byId("distance").textContent = Math.round(data.distanceMetres) + " m";
  const list = byId("route-steps");
  list.innerHTML = "";
  data.locations.forEach((location,index) => {
    const li = document.createElement("li");
    const kind = index === 0 ? "START" : index === data.locations.length-1 ? "DESTINATION" : "WAYPOINT " + index;
    li.innerHTML = '<span class="step-dot"></span><span><span class="route-step-name">'+escapeHtml(location.name)+'</span><span class="route-step-kind">'+kind+'</span></span>';
    list.appendChild(li);
  });
  byId("geometry-note").textContent = "Route follows verified GPS geometry where available. Any segment without collected geometry is displayed as a straight connector.";
}
function clearRouteDetails() {
  clearRoute();
  byId("route-result").classList.add("hidden");
  byId("route-empty").classList.remove("hidden");
}
async function loadLocations() {
  try {
    const response = await fetch("/api/locations");
    if (!response.ok) throw new Error("Could not load campus locations.");
    campusLocations = await response.json();
    fillLocations(campusLocations);
    if (campusLocations.length) {
      fromSelect.value = campusLocations[0].name;
      toSelect.value = campusLocations.length > 1 ? campusLocations[campusLocations.length-1].name : campusLocations[0].name;
      algorithmStart.value = campusLocations[0].name;
    }
    showCampusLocations();
    setNotice("Campus markers loaded. Verified pedestrian connections are being collected.");
    byId("map-subtitle").textContent = campusLocations.length + " registered campus locations";
  } catch (error) {
    setNotice(error.message);
    setError(error.message);
  }
}
async function findRoute() {
  setError("");
  const from = selectedLocationId(fromSelect), to = selectedLocationId(toSelect);
  if (!from || !to) { setError("Please choose both a starting point and a destination."); return; }
  if (from === to) { setError("Your starting point and destination are the same."); return; }
  const button = byId("find-route");
  button.disabled = true; button.textContent = "Finding route…";
  try {
    const response = await fetch("/api/route?from="+encodeURIComponent(from)+"&to="+encodeURIComponent(to));
    const data = await response.json();
    if (!response.ok) throw new Error(data.error || "No route could be calculated.");
    drawRoute(data.geometry);
    showRouteDetails(data);
    setNotice("Shortest route calculated using Dijkstra's algorithm on the campus weighted graph.");
  } catch (error) {
    clearRouteDetails();
    setError(error.message);
    setNotice(error.message);
  } finally {
    button.disabled = false; button.innerHTML = 'Find shortest route <span>→</span>';
  }
}
async function runTraversal(algorithm) {
  const start = selectedLocationId(algorithmStart);
  if (!start) { byId("algorithm-output").textContent = "Choose a starting location first."; return; }
  try {
    const response = await fetch("/api/traversal?algorithm="+algorithm+"&start="+encodeURIComponent(start));
    const data = await response.json();
    if (!response.ok) throw new Error(data.error || "Traversal failed.");
    const title = algorithm.toUpperCase() === "BFS" ? "BREADTH-FIRST SEARCH" : "DEPTH-FIRST SEARCH";
    byId("algorithm-output").textContent = title+"\nVisited "+data.visited.length+" connected location(s):\n"+data.visited.map(item=>item.name).join(" → ")+"\n\nOnly connected vertices in the current campus graph are visited.";
  } catch (error) { byId("algorithm-output").textContent = error.message; }
}
async function runDemo() {
  try {
    const response = await fetch("/api/demo");
    const data = await response.json();
    byId("algorithm-output").textContent = data.report;
    clearRoute();
    setNotice("Illustrative algorithm demo uses a separate sample graph, not verified UCC paths.");
  } catch (error) { byId("algorithm-output").textContent = error.message; }
}
byId("find-route").addEventListener("click",findRoute);
byId("swap").addEventListener("click",()=>{
  const value=fromSelect.value; fromSelect.value=toSelect.value; toSelect.value=value;
});
byId("run-bfs").addEventListener("click",()=>runTraversal("bfs"));
byId("run-dfs").addEventListener("click",()=>runTraversal("dfs"));
byId("run-demo").addEventListener("click",runDemo);
initMap();
loadLocations();
