const byId = id => document.getElementById(id);
const fromSelect = byId("from");
const toSelect = byId("to");
const algorithmStart = byId("algorithm-start");
const locationOptions = byId("campus-location-options");
let campusLocations = [];
let routeLayer = null;
let gpsMarker = null;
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
  if (gpsMarker) map.removeLayer(gpsMarker);
  routeLayer = null;
  gpsMarker = null;
}
function drawRoute(points, gpsStartLocation) {
  clearRoute();
  if (!points || !points.length) return;
  routeLayer = L.polyline(points,{color:"#145dcc",weight:6,opacity:.95,lineCap:"round",lineJoin:"round",dashArray:gpsStartLocation ? "9 7" : null}).addTo(map);
  if (gpsStartLocation) gpsMarker = L.circleMarker([gpsStartLocation.latitude,gpsStartLocation.longitude],{radius:9,color:"#fff",weight:3,fillColor:"#16a36a",fillOpacity:1}).bindPopup("<strong>Your current GPS position</strong>").addTo(map);
  if (points.length === 1) map.setView(points[0],17);
  else map.fitBounds(routeLayer.getBounds().pad(.2),{maxZoom:18});
}
function showRouteDetails(data) {
  byId("route-empty").classList.add("hidden");
  byId("route-result").classList.remove("hidden");
  byId("distance").textContent = Math.round(data.distanceMetres) + " m";\n  byId("distance-label").textContent = data.simulated ? "SIMULATED DISTANCE — NOT VERIFIED" : "VERIFIED ROUTE DISTANCE";
  const list = byId("route-steps");
  list.innerHTML = "";
  data.locations.forEach((location,index) => {
    const li = document.createElement("li");
    const kind = index === 0 ? "START" : index === data.locations.length-1 ? "DESTINATION" : "WAYPOINT " + index;
    li.innerHTML = '<span class="step-dot"></span><span><span class="route-step-name">'+escapeHtml(location.name)+'</span><span class="route-step-kind">'+kind+'</span></span>';
    list.appendChild(li);
  });
  byId("geometry-note").textContent = data.simulated ? "DEMO SIMULATION — the route shape and distance are synthetic, not verified UCC pedestrian directions." : "Verified campus graph route.";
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
  const gpsMode = byId("journey-mode-gps").checked;
  const from = selectedLocationId(fromSelect), to = selectedLocationId(toSelect);
  if (!to) { setError("Please choose a destination."); return; }
  if (!gpsMode && !from) { setError("Please choose a starting point."); return; }
  if (!gpsMode && from === to) { setError("Your starting point and destination are the same."); return; }
  const button = byId("find-route");
  button.disabled = true; button.textContent = "Finding route…";
  try {
    let routeUrl = "/api/route?to="+encodeURIComponent(to);
    if (gpsMode) {
      if (!navigator.geolocation) throw new Error("This browser does not support GPS location.");
      const position = await new Promise((resolve,reject)=>navigator.geolocation.getCurrentPosition(resolve,reject,{enableHighAccuracy:true,timeout:15000,maximumAge:10000}));
      routeUrl += "&lat="+encodeURIComponent(position.coords.latitude)+"&lon="+encodeURIComponent(position.coords.longitude);
      setNotice("GPS position acquired. Calculating the route…");
    } else routeUrl += "&from="+encodeURIComponent(from);
    const response = await fetch(routeUrl);
    const data = await response.json();
    if (!response.ok) throw new Error(data.error || "No route could be calculated.");
    drawRoute(data.geometry, data.gpsStart ? data.locations[0] : null);
    showRouteDetails(data);
    setNotice(data.simulated ? "SIMULATION ONLY — not for real-world navigation." : "Shortest verified route calculated using Dijkstra's algorithm.");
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
const updateJourneyMode = () => byId("from-field").classList.toggle("hidden",byId("journey-mode-gps").checked);
byId("journey-mode-gps").addEventListener("change",updateJourneyMode);
byId("journey-mode-manual").addEventListener("change",updateJourneyMode);
byId("swap").addEventListener("click",()=>{
  const value=fromSelect.value; fromSelect.value=toSelect.value; toSelect.value=value;
});
byId("run-bfs").addEventListener("click",()=>runTraversal("bfs"));
byId("run-dfs").addEventListener("click",()=>runTraversal("dfs"));
byId("run-demo").addEventListener("click",runDemo);
initMap();
loadLocations();
