const byId = id => document.getElementById(id);
const fromSelect = byId("from");
const toSelect = byId("to");
const algorithmStart = byId("algorithm-start");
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
function setupAutocomplete(input) {
  const menu = input.closest(".autocomplete").querySelector(".suggestions");
  let activeIndex = -1;
  function close() { menu.classList.remove("open"); input.setAttribute("aria-expanded", "false"); activeIndex = -1; }
  function choose(location) { input.value = location.name; close(); input.dispatchEvent(new Event("change", {bubbles:true})); }
  function render() {
    const query = input.value.trim().toLocaleLowerCase();
    const matches = campusLocations.filter(location => !query || location.name.toLocaleLowerCase().includes(query)).slice(0, 9);
    menu.innerHTML = "";
    if (!matches.length) {
      const empty = document.createElement("div"); empty.className = "suggestion-empty"; empty.textContent = "No matching campus locations"; menu.appendChild(empty);
    } else matches.forEach(location => {
      const option = document.createElement("button"); option.type = "button"; option.className = "suggestion-option"; option.setAttribute("role", "option"); option.setAttribute("aria-selected", "false");
      const name = document.createElement("span"); name.textContent = location.name;
      const site = document.createElement("small"); site.textContent = location.site === "old" ? "Southern / Old Site" : "Northern / New Site";
      option.append(name, site); option.addEventListener("mousedown", event => event.preventDefault()); option.addEventListener("click", () => choose(location)); menu.appendChild(option);
    });
    menu.classList.add("open"); input.setAttribute("aria-expanded", "true"); activeIndex = -1;
  }
  input.addEventListener("focus", render); input.addEventListener("input", render);
  input.addEventListener("keydown", event => {
    const options = [...menu.querySelectorAll(".suggestion-option")];
    if (event.key === "ArrowDown" && options.length) { event.preventDefault(); activeIndex = Math.min(activeIndex + 1, options.length - 1); }
    else if (event.key === "ArrowUp" && options.length) { event.preventDefault(); activeIndex = Math.max(activeIndex - 1, 0); }
    else if (event.key === "Enter" && activeIndex >= 0 && options[activeIndex]) { event.preventDefault(); options[activeIndex].click(); return; }
    else if (event.key === "Escape") { close(); return; } else return;
    options.forEach((option,index) => { option.classList.toggle("active",index===activeIndex); option.setAttribute("aria-selected",String(index===activeIndex)); });
  });
  input.addEventListener("blur", () => window.setTimeout(close, 120));
}
function selectedLocationId(input) {
  const value = input.value.trim().toLocaleLowerCase();
  const match = campusLocations.find(location => location.name.toLocaleLowerCase() === value || location.id.toLocaleLowerCase() === value);
  return match ? match.id : "";
}
function initMap() {
  map = L.map("map",{zoomControl:true,minZoom:13,maxZoom:20,maxBoundsViscosity:.9,scrollWheelZoom:true}).setView([5.1128,-1.2888],14);
  L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png",{minZoom:13,maxZoom:20,attribution:'&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'}).addTo(map);
  markerLayer = L.layerGroup().addTo(map);
}
function showCampusLocations() {
  markerLayer.clearLayers();
  campusLocations.forEach(location => L.marker([location.latitude,location.longitude]).bindPopup("<strong>"+escapeHtml(location.name)+"</strong><br><small>Campus reference point — verification pending</small>").addTo(markerLayer));
  if (campusLocations.length) { const bounds=L.latLngBounds(campusLocations.map(location=>[location.latitude,location.longitude])); map.setMaxBounds(bounds.pad(.55)); map.fitBounds(bounds.pad(.2),{maxZoom:16}); }
}
function clearRoute() { if(routeLayer)map.removeLayer(routeLayer); if(gpsMarker)map.removeLayer(gpsMarker); routeLayer=null; gpsMarker=null; }
function drawRoute(points,gpsStartLocation) {
  clearRoute(); if(!points||!points.length)return;
  routeLayer=L.polyline(points,{color:"#145dcc",weight:6,opacity:.95,lineCap:"round",lineJoin:"round",dashArray:gpsStartLocation?"9 7":null}).addTo(map);
  if(gpsStartLocation)gpsMarker=L.circleMarker([gpsStartLocation.latitude,gpsStartLocation.longitude],{radius:9,color:"#fff",weight:3,fillColor:"#16a36a",fillOpacity:1}).bindPopup("<strong>Your current GPS position</strong>").addTo(map);
  if(points.length===1)map.setView(points[0],17);else map.fitBounds(routeLayer.getBounds().pad(.2),{maxZoom:18});
}
function showRouteDetails(data) {
  byId("route-empty").classList.add("hidden"); byId("route-result").classList.remove("hidden");
  byId("distance").textContent=Math.round(data.distanceMetres)+" m"; byId("distance-label").textContent="OPENSTREETMAP WALKING DISTANCE · ENDPOINT-CHECKED";
  const list=byId("route-steps"); list.innerHTML="";
  data.locations.forEach((location,index)=>{const li=document.createElement("li");const kind=index===0?"START":index===data.locations.length-1?"DESTINATION":"JUNCTION / WAYPOINT "+index;li.innerHTML='<span class="step-dot"></span><span><span class="route-step-name">'+escapeHtml(location.name)+'</span><span class="route-step-kind">'+kind+'</span></span>';list.appendChild(li);});
  const directionsPanel=byId("walking-directions-panel"); const directions=byId("walking-instructions"); directions.innerHTML=""; (data.maneuvers||[]).forEach(instruction=>{const item=document.createElement("li");item.textContent=instruction;directions.appendChild(item);}); directionsPanel.classList.toggle("hidden",directions.children.length===0); byId("geometry-note").textContent=(data.notice||"Walking geometry is from OpenStreetMap; campus coordinates still need field verification.")+" Endpoint offsets: start "+Math.round(data.startOffsetMetres)+" m, destination "+Math.round(data.endOffsetMetres)+" m.";
}
function clearRouteDetails(){clearRoute();byId("route-result").classList.add("hidden");byId("route-empty").classList.remove("hidden");}
async function loadLocations(){
  try{
    const response=await fetch("/api/locations");if(!response.ok)throw new Error("Could not load campus locations.");
    campusLocations=await response.json();[fromSelect,toSelect,algorithmStart].forEach(setupAutocomplete);
    if(campusLocations.length){fromSelect.value="Sam Jonah Library";toSelect.value="Science Market";algorithmStart.value="Sam Jonah Library";}
    showCampusLocations();setNotice("40 searchable campus reference points loaded. Coordinates are not yet verified; routes are rejected if the mapped path is too far from either selected point.");
    byId("map-subtitle").textContent=campusLocations.length+" demonstration campus locations · New and Old Sites";
  }catch(error){setNotice(error.message);setError(error.message);}
}
async function findRoute(){
  setError("");const gpsMode=byId("journey-mode-gps").checked;const from=selectedLocationId(fromSelect),to=selectedLocationId(toSelect);
  if(!to){setError("Choose a destination from the suggestions.");return;}if(!gpsMode&&!from){setError("Choose a starting point from the suggestions.");return;}if(!gpsMode&&from===to){setError("Your starting point and destination are the same.");return;}
  const button=byId("find-route");button.disabled=true;button.textContent="Finding route…";
  try{
    let routeUrl="/api/route?to="+encodeURIComponent(to);let gpsOrigin=null;
    if(gpsMode){if(!navigator.geolocation)throw new Error("This browser does not support GPS location.");const position=await new Promise((resolve,reject)=>navigator.geolocation.getCurrentPosition(resolve,reject,{enableHighAccuracy:true,timeout:15000,maximumAge:10000}));gpsOrigin={latitude:position.coords.latitude,longitude:position.coords.longitude};routeUrl+="&lat="+encodeURIComponent(gpsOrigin.latitude)+"&lon="+encodeURIComponent(gpsOrigin.longitude);setNotice("GPS position acquired. Finding a direct mapped pedestrian route to your destination…");}
    else routeUrl+="&from="+encodeURIComponent(from);
    const response=await fetch(routeUrl);const data=await response.json();if(!response.ok)throw new Error(data.error||"No route could be calculated.");
    drawRoute(data.geometry,gpsOrigin);showRouteDetails(data);setNotice("A mapped pedestrian route was found and its endpoints passed the proximity check. Campus building coordinates still require verification.");
  }catch(error){clearRouteDetails();setError(error.message);setNotice(error.message);}
  finally{button.disabled=false;button.innerHTML='Find shortest route <span>→</span>';}
}
async function runTraversal(algorithm){
  const start=selectedLocationId(algorithmStart);if(!start){byId("algorithm-output").textContent="Choose a starting location from the suggestions.";return;}
  try{const response=await fetch("/api/traversal?algorithm="+algorithm+"&start="+encodeURIComponent(start));const data=await response.json();if(!response.ok)throw new Error(data.error||"Traversal failed.");
    const title=algorithm.toUpperCase()==="BFS"?"BREADTH-FIRST SEARCH":"DEPTH-FIRST SEARCH";
    byId("algorithm-output").textContent=title+"\nVisited "+data.visited.length+" connected location(s):\n"+data.visited.map(item=>item.name).join(" → ")+"\n\nThe traversal follows the illustrative connected campus graph.";
  }catch(error){byId("algorithm-output").textContent=error.message;}
}
async function runDemo(){try{const response=await fetch("/api/demo");const data=await response.json();byId("algorithm-output").textContent=data.report;clearRoute();setNotice("Illustrative algorithm demo uses a separate sample graph, not verified UCC paths.");}catch(error){byId("algorithm-output").textContent=error.message;}}
byId("find-route").addEventListener("click",findRoute);
const updateJourneyMode=()=>byId("from-field").classList.toggle("hidden",byId("journey-mode-gps").checked);
byId("journey-mode-gps").addEventListener("change",updateJourneyMode);byId("journey-mode-manual").addEventListener("change",updateJourneyMode);
byId("swap").addEventListener("click",()=>{const value=fromSelect.value;fromSelect.value=toSelect.value;toSelect.value=value;});
byId("run-bfs").addEventListener("click",()=>runTraversal("bfs"));byId("run-dfs").addEventListener("click",()=>runTraversal("dfs"));byId("run-demo").addEventListener("click",runDemo);
document.addEventListener("click",event=>{if(!event.target.closest(".autocomplete"))document.querySelectorAll(".suggestions.open").forEach(menu=>menu.classList.remove("open"));});
initMap();loadLocations();
