const byId = id => document.getElementById(id);
const fromSelect = byId("from");
const toSelect = byId("to");
const algorithmStart = byId("algorithm-start");
let campusLocations = [];
let routeMarker = null;
let gpsMarker = null;
let campusMarkers = [];
let map = null;
let is3DView = true;
let campusPaletteApplied = false;
let satelliteMode = false;
let satelliteOriginalVisibility = new Map();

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
      const empty = document.createElement("div"); empty.className = "suggestion-empty"; empty.textContent = "No matching places found"; menu.appendChild(empty);
    } else matches.forEach(location => {
      const option = document.createElement("button"); option.type = "button"; option.className = "suggestion-option"; option.setAttribute("role", "option"); option.setAttribute("aria-selected", "false");
      const name = document.createElement("span"); name.textContent = location.name;
      const site = document.createElement("small"); site.textContent = (location.type || "Campus location") + " · " + (location.site === "old" ? "Old Site / Southern area" : location.site === "nearby" ? "Cape Coast / nearby" : "New Site / Northern area");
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


function applyCampusPalette() {
  if (campusPaletteApplied || !map || !map.isStyleLoaded()) return;
  const layers = map.getStyle().layers || [];
  layers.forEach(layer => {
    const id = layer.id.toLowerCase();
    try {
      if (layer.type === "background") map.setPaintProperty(layer.id, "background-color", "#f3f0e7");
      else if (id.includes("water")) {
        if (layer.type === "fill") map.setPaintProperty(layer.id, "fill-color", "#b8dce8");
        if (layer.type === "line") map.setPaintProperty(layer.id, "line-color", "#8fc7d8");
      } else if (id.includes("park") || id.includes("grass") || id.includes("wood") || id.includes("garden") || id.includes("landcover") || id.includes("landuse")) {
        if (layer.type === "fill") {
          const wooded = id.includes("wood") || id.includes("forest");
          map.setPaintProperty(layer.id, "fill-color", wooded ? "#b9d2ad" : "#d5e5c7");
          map.setPaintProperty(layer.id, "fill-opacity", 0.94);
        }
      } else if (id.includes("building") && layer.type === "fill") {
        map.setPaintProperty(layer.id, "fill-color", [
          "match", ["get", "building"],
          ["university", "school", "college"], "#d9c4a4",
          ["apartments", "dormitory", "residential"], "#d8c6b2",
          ["commercial", "retail", "office"], "#c9c4b9",
          "#e5d5c1"
        ]);
        map.setPaintProperty(layer.id, "fill-outline-color", "#b8a58f");
      } else if ((id.includes("road") || id.includes("transportation") || id.includes("street")) && layer.type === "line") {
        const major = /motorway|trunk|primary|major|highway/.test(id);
        const path = /path|footway|pedestrian|cycleway/.test(id);
        map.setPaintProperty(layer.id, "line-color", path ? "#c7b58f" : major ? "#e9b979" : "#fffdf7");
        map.setPaintProperty(layer.id, "line-opacity", path ? 0.95 : 0.88);
        map.setPaintProperty(layer.id, "line-width", [
          "interpolate", ["linear"], ["zoom"],
          11, path ? 0.45 : 0.7,
          14, path ? 1.1 : major ? 3.2 : 1.8,
          17, path ? 2.2 : major ? 8 : 5
        ]);
      }
    } catch (error) { console.debug("Keeping default map paint for", layer.id); }
  });
  campusPaletteApplied = true;
}

// Terrain DEM disabled: the remote raster-dem source caused MapLibre tile-wrap
// errors that could interrupt map rendering and zoom/pan interactions.

function add3DBuildings() {
  const style = map.getStyle();
  const hasBuildingSource = style.sources && style.sources.openmaptiles;
  if (!hasBuildingSource || style.layers.some(layer => layer.id === "ucc-3d-buildings")) return;
  const firstSymbol = style.layers.find(layer => layer.type === "symbol");
  map.addLayer({
    id: "ucc-3d-buildings",
    type: "fill-extrusion",
    source: "openmaptiles",
    "source-layer": "building",
    minzoom: 13.2,
    paint: {
      "fill-extrusion-color": [
        "match", ["get", "building"],
        ["university", "school", "college"], "#d8c09d",
        ["apartments", "dormitory", "residential"], "#c9b59f",
        ["commercial", "retail", "office"], "#bdb9ae",
        "#dfc9aa"
      ],
      "fill-extrusion-height": [
        "max", 3,
        ["coalesce", ["to-number", ["get", "render_height"]], ["to-number", ["get", "height"]], ["*", ["to-number", ["get", "building:levels"]], 3.2], 8]
      ],
      "fill-extrusion-base": ["coalesce", ["to-number", ["get", "render_min_height"]], ["to-number", ["get", "min_height"]], 0],
      "fill-extrusion-opacity": 0.96,
      "fill-extrusion-vertical-gradient": true
    }
  }, firstSymbol ? firstSymbol.id : undefined);
}


function addCampusDetailLayers() {
  const style = map.getStyle();
  if (!style.sources || !style.sources.openmaptiles) return;
  const firstSymbol = style.layers.find(layer => layer.type === "symbol");
  const before = firstSymbol ? firstSymbol.id : undefined;

  // Give mapped roads a subtle outer edge and a clean inner surface.
  // These are styling layers over real OSM road geometry, not invented roads.
  if (!map.getLayer("ucc-road-casings")) {
    map.addLayer({
      id: "ucc-road-casings",
      type: "line",
      source: "openmaptiles",
      "source-layer": "transportation",
      filter: ["in", ["get", "class"], ["literal", ["motorway", "trunk", "primary", "secondary", "tertiary", "minor", "service", "track", "path", "pedestrian", "footway", "cycleway"]]],
      layout: { "line-cap": "round", "line-join": "round" },
      paint: {
        "line-color": ["match", ["get", "class"],
          ["motorway", "trunk", "primary"], "#c5a77e",
          ["path", "pedestrian", "footway", "cycleway"], "#b9a982",
          "#c9c3b5"],
        "line-width": ["interpolate", ["linear"], ["zoom"], 12, 0.8, 15, 2.8, 18, 8.5],
        "line-opacity": 0.9
      }
    }, before);
  }
  if (!map.getLayer("ucc-road-surfaces")) {
    map.addLayer({
      id: "ucc-road-surfaces",
      type: "line",
      source: "openmaptiles",
      "source-layer": "transportation",
      filter: ["in", ["get", "class"], ["literal", ["motorway", "trunk", "primary", "secondary", "tertiary", "minor", "service", "track", "path", "pedestrian", "footway", "cycleway"]]],
      layout: { "line-cap": "round", "line-join": "round" },
      paint: {
        "line-color": ["match", ["get", "class"],
          ["motorway", "trunk", "primary"], "#f4dfbd",
          ["path", "pedestrian", "footway", "cycleway"], "#e4d7b8",
          "#fffdf7"],
        "line-width": ["interpolate", ["linear"], ["zoom"], 12, 0.45, 15, 1.9, 18, 6.2],
        "line-opacity": 0.98
      }
    }, before);
  }

  // Thin footprint edges make individual 3D blocks easier to distinguish.
  if (!map.getLayer("ucc-building-footprint-edges")) {
    map.addLayer({
      id: "ucc-building-footprint-edges",
      type: "line",
      source: "openmaptiles",
      "source-layer": "building",
      minzoom: 13.2,
      paint: {
        "line-color": "#8e806d",
        "line-width": ["interpolate", ["linear"], ["zoom"], 13, 0.25, 17, 0.9],
        "line-opacity": 0.62
      }
    }, before);
  }
}

function setSatelliteMode(enabled) {
  if (!map || !map.isStyleLoaded()) return;
  const satelliteLayerId = 'ucc-satellite-imagery-layer';
  if (!map.getSource('ucc-satellite-imagery')) {
    map.addSource('ucc-satellite-imagery', {
      type: 'raster',
      tiles: ['https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}'],
      tileSize: 256, maxzoom: 19,
      attribution: 'Imagery © Esri, Vantor, Earthstar Geographics, and the GIS User Community'
    });
    const firstSymbol = map.getStyle().layers.find(layer => layer.type === 'symbol');
    map.addLayer({ id: satelliteLayerId, type: 'raster', source: 'ucc-satellite-imagery', paint: { 'raster-opacity': 1 } }, firstSymbol ? firstSymbol.id : undefined);
  }
  if (enabled) {
    satelliteOriginalVisibility.clear();
    map.getStyle().layers.forEach(layer => {
      if (layer.id === satelliteLayerId || layer.type === 'symbol' || layer.id.startsWith('selected-walking-route')) return;
      const current = map.getLayoutProperty(layer.id, 'visibility');
      satelliteOriginalVisibility.set(layer.id, current || 'visible');
      map.setLayoutProperty(layer.id, 'visibility', 'none');
    });
    map.setLayoutProperty(satelliteLayerId, 'visibility', 'visible');
  } else {
    satelliteOriginalVisibility.forEach((visibility, layerId) => {
      if (map.getLayer(layerId)) map.setLayoutProperty(layerId, 'visibility', visibility);
    });
    satelliteOriginalVisibility.clear();
    map.setLayoutProperty(satelliteLayerId, 'visibility', 'none');
  }
  satelliteMode = enabled;
  const button = byId('satellite-toggle');
  button.textContent = enabled ? 'Satellite: On' : 'Satellite view';
  button.setAttribute('aria-pressed', String(enabled));
  button.classList.toggle('active', enabled);
  byId('map-tag').textContent = enabled ? 'REAL CAMPUS IMAGERY' : (is3DView ? '3D CAMPUS VIEW' : '2D CAMPUS VIEW');
  setNotice(enabled ? 'Satellite imagery shows actual roofs, vegetation and ground colours from aerial photography. Switch it off to return to mapped 3D building footprints.' : 'Vector campus view restored. Raised buildings appear where OpenStreetMap has building footprints and height data.');
}
function initMap() {
  map = new maplibregl.Map({
    container: "map",
    style: "https://tiles.openfreemap.org/styles/liberty",
    center: [-1.2875, 5.1115],
    zoom: 12.2,
    pitch: 48,
    bearing: -24,
    maxPitch: 68,
    minZoom: 10.8,
    maxZoom: 20,
    attributionControl: { compact: true }
  });
  map.addControl(new maplibregl.NavigationControl({ visualizePitch: true }), "top-right");
  map.addControl(new maplibregl.ScaleControl({ maxWidth: 110, unit: "metric" }), "bottom-right");
  map.on("load", () => {
    applyCampusPalette();
    add3DBuildings();
    addCampusDetailLayers();
    setNotice("3D campus view enabled with raised building footprints, clearer road edges and more detailed pathways. Building detail depends on OpenStreetMap coverage.");
    if (campusLocations.length) { showCampusLocations(); applySharedLocationQuery(); }
  });
  map.on("styledata", () => {
    if (is3DView && map.isStyleLoaded()) { add3DBuildings(); addCampusDetailLayers(); }
  });
  map.on("error", event => {
    if (event && event.error) console.warn("Map rendering notice:", event.error.message);
  });
}

function showCampusLocations() {
  campusMarkers.forEach(marker => marker.remove());
  if (!map || !window.maplibregl) return;
  campusMarkers = [];
  if (map && map.isStyleLoaded()) {
    const features=campusLocations.map(location=>({type:"Feature",properties:{id:location.id,name:location.name,category:location.category||location.type||"Campus facility"},geometry:{type:"Point",coordinates:[location.longitude,location.latitude]}}));
    const labelData={type:"FeatureCollection",features};
    if(map.getSource("ucc-location-labels")) map.getSource("ucc-location-labels").setData(labelData);
    else {
      map.addSource("ucc-location-labels",{type:"geojson",data:labelData});
      map.addLayer({id:"ucc-location-labels-layer",type:"symbol",source:"ucc-location-labels",minzoom:15.3,
        layout:{"text-field":["get","name"],"text-font":["Open Sans Semibold","Arial Unicode MS Bold"],"text-size":["interpolate",["linear"],["zoom"],15.3,10,18,13],"text-offset":[0,1.25],"text-anchor":"top","text-max-width":12,"text-optional":true},
        paint:{"text-color":"#263b34","text-halo-color":"#ffffff","text-halo-width":1.6,"text-halo-blur":0.4}});
    }
  }
  campusLocations.forEach(location => {
    const element = document.createElement("div");
    element.className = "campus-marker " + (location.site === "old" ? "site-old" : "site-north");
    element.setAttribute("aria-label", location.name);
    const popup = new maplibregl.Popup({ offset: 18, closeButton: true })
      .setHTML("<strong>" + escapeHtml(location.name) + "</strong><br><small>" + escapeHtml(location.category || location.type || "Campus location") + " · " + escapeHtml(location.area || "UCC campus") + "</small>");
    const marker = new maplibregl.Marker({ element, anchor: "bottom" })
      .setLngLat([location.longitude, location.latitude])
      .setPopup(popup)
      .addTo(map);
    campusMarkers.push(marker);
  });
  if (campusLocations.length) {
    const campusBounds = campusLocations.reduce((result, location) => result.extend([location.longitude, location.latitude]),
      new maplibregl.LngLatBounds([campusLocations[0].longitude, campusLocations[0].latitude],
                                  [campusLocations[0].longitude, campusLocations[0].latitude]));
    // Keep a generous movement buffer around both UCC sites so users can pan
    // beyond the outermost pins and follow the approaches to the campus gates.
    const southWest = campusBounds.getSouthWest();
    const northEast = campusBounds.getNorthEast();
    const campusNavigationBounds = new maplibregl.LngLatBounds(
      [southWest.lng - 0.0045, southWest.lat - 0.0035],
      [northEast.lng + 0.0045, northEast.lat + 0.0035]
    );
    map.setMaxBounds(campusNavigationBounds.toArray());
    map.fitBounds(campusNavigationBounds, {
      padding: { top: 64, right: 64, bottom: 64, left: 64 },
      maxZoom: 14.8,
      pitch: is3DView ? 50 : 0,
      bearing: is3DView ? -24 : 0,
      duration: window.matchMedia("(prefers-reduced-motion: reduce)").matches ? 0 : 2300,
      easing: t => 1 - Math.pow(1 - t, 3)
    });
  }
}

function clearRoute() {
  if (map && map.getLayer("selected-walking-route")) map.removeLayer("selected-walking-route");
  if (map && map.getLayer("selected-walking-route-glow")) map.removeLayer("selected-walking-route-glow");
  if (map && map.getSource("selected-walking-route")) map.removeSource("selected-walking-route");
  if (routeMarker) routeMarker.remove();
  if (gpsMarker) gpsMarker.remove();
  routeMarker = null;
  gpsMarker = null;
}

function drawRoute(points,gpsStartLocation) {
  clearRoute();
  if (!points || !points.length) return;
  const coordinates = points.map(point => [point[1], point[0]]);
  map.addSource("selected-walking-route", {
    type: "geojson",
    data: { type: "FeatureCollection", features: [] }
  });
  map.addLayer({
    id: "selected-walking-route-glow", type: "line", source: "selected-walking-route",
    layout: { "line-join": "round", "line-cap": "round" },
    paint: { "line-color": "#00b7b0", "line-width": 14, "line-opacity": 0.22, "line-blur": 2.5 }
  });
  map.addLayer({
    id: "selected-walking-route", type: "line", source: "selected-walking-route",
    layout: { "line-join": "round", "line-cap": "round" },
    paint: { "line-color": "#087f8c", "line-width": 5.5, "line-opacity": 0.98 }
  });
  if (gpsStartLocation) {
    const element = document.createElement("div");
    element.className = "gps-marker";
    gpsMarker = new maplibregl.Marker({ element })
      .setLngLat([gpsStartLocation.longitude, gpsStartLocation.latitude])
      .setPopup(new maplibregl.Popup({ offset: 15 }).setText("Your current GPS position"))
      .addTo(map);
  }
  const bounds = coordinates.reduce((result, coordinate) => result.extend(coordinate),
    new maplibregl.LngLatBounds(coordinates[0], coordinates[0]));
  const reducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  if (coordinates.length === 1) {
    map.flyTo({ center: coordinates[0], zoom: 17, pitch: is3DView ? 55 : 0, duration: reducedMotion ? 0 : 1700 });
    map.getSource("selected-walking-route").setData({type:"Feature",properties:{},geometry:{type:"LineString",coordinates}});
    return;
  }
  map.fitBounds(bounds, { padding: 100, maxZoom: 18, pitch: is3DView ? 55 : 0, bearing: is3DView ? -18 : 0,
    duration: reducedMotion ? 0 : 1900, easing: t => 1 - Math.pow(1 - t, 3) });
  if (reducedMotion || coordinates.length < 3) {
    map.getSource("selected-walking-route").setData({type:"Feature",properties:{},geometry:{type:"LineString",coordinates}});
    return;
  }
  // Reveal the actual pedestrian geometry progressively from origin to destination.
  const cumulative = [0];
  for (let i = 1; i < coordinates.length; i++) {
    const meanLat = (coordinates[i - 1][1] + coordinates[i][1]) * Math.PI / 360;
    const dx = (coordinates[i][0] - coordinates[i - 1][0]) * Math.cos(meanLat);
    const dy = coordinates[i][1] - coordinates[i - 1][1];
    cumulative.push(cumulative[i - 1] + Math.hypot(dx, dy));
  }
  const total = cumulative[cumulative.length - 1] || 1;
  const duration = Math.min(3200, Math.max(1300, coordinates.length * 24));
  let frameStart = null;
  function revealFrame(timestamp) {
    if (!map.getSource("selected-walking-route")) return;
    if (frameStart === null) frameStart = timestamp;
    const progress = Math.min(1, (timestamp - frameStart) / duration);
    const target = total * (1 - Math.pow(1 - progress, 2.4));
    let segment = 1;
    while (segment < cumulative.length - 1 && cumulative[segment] < target) segment++;
    const visible = coordinates.slice(0, segment);
    const segmentLength = cumulative[segment] - cumulative[segment - 1];
    const segmentProgress = segmentLength ? (target - cumulative[segment - 1]) / segmentLength : 1;
    const a = coordinates[segment - 1], b = coordinates[segment];
    visible.push([a[0] + (b[0] - a[0]) * segmentProgress, a[1] + (b[1] - a[1]) * segmentProgress]);
    map.getSource("selected-walking-route").setData({type:"Feature",properties:{},geometry:{type:"LineString",coordinates:visible}});
    if (progress < 1) window.requestAnimationFrame(revealFrame);
  }
  window.requestAnimationFrame(revealFrame);
}
function updateMapView() {
  is3DView = !is3DView;
  map.easeTo({ pitch: is3DView ? 60 : 0, bearing: is3DView ? -24 : 0, duration: window.matchMedia("(prefers-reduced-motion: reduce)").matches ? 0 : 1450, easing: t => 1 - Math.pow(1 - t, 3) });
  byId("map-view-toggle").textContent = is3DView ? "Switch to 2D" : "Switch to 3D";
  byId("map-view-toggle").setAttribute("aria-pressed", String(is3DView));
  byId("map-tag").textContent = satelliteMode ? "REAL CAMPUS IMAGERY" : (is3DView ? "3D CAMPUS VIEW" : "2D CAMPUS VIEW");
  byId("map-subtitle").textContent = is3DView ? "Tilted 3D campus map · Rotate and zoom to explore" : "2D campus map · Select locations to plan a route";
  if (!satelliteMode) setNotice(is3DView
    ? "Enhanced 3D perspective enabled. Raised buildings, outlined footprints and clearer road/path detail are active."
    : "2D top-down view enabled. Switch back to 3D to explore the campus in perspective.");
}

function formatWalkingDuration(seconds) {
  const mins=Math.max(1,Math.round((Number(seconds)||0)/60));
  return mins>=60?Math.floor(mins/60)+" hr "+(mins%60)+" min":mins+" min";
}
function renderRouteOption(option,locations,gpsOrigin,notice) {
  drawRoute(option.geometry,gpsOrigin);
  byId("distance").textContent=Math.round(option.distanceMetres)+" m";
  byId("distance-label").textContent="OPENSTREETMAP WALKING DISTANCE · ENDPOINT-CHECKED";
  byId("duration").textContent=formatWalkingDuration(option.durationSeconds);
  const list=byId("route-steps");list.innerHTML="";
  locations.forEach((location,index)=>{const li=document.createElement("li");const kind=index===0?"START":index===locations.length-1?"DESTINATION":"JUNCTION / WAYPOINT "+index;li.innerHTML='<span class="step-dot"></span><span><span class="route-step-name">'+escapeHtml(location.name)+'</span><span class="route-step-kind">'+kind+'</span></span>';list.appendChild(li);});
  const directionsPanel=byId("walking-directions-panel");const directions=byId("walking-instructions");directions.innerHTML="";
  (option.maneuvers||[]).forEach(instruction=>{const item=document.createElement("li");item.textContent=instruction;directions.appendChild(item);});
  directionsPanel.classList.toggle("hidden",directions.children.length===0);
  byId("geometry-note").textContent=(notice||"Walking geometry is from OpenStreetMap; campus coordinates still need field verification.")
    +" Endpoint offsets: start "+Math.round(option.startOffsetMetres)+" m, destination "+Math.round(option.endOffsetMetres)+" m.";
}
function showRouteDetails(data,gpsOrigin=null) {
  byId("route-empty").classList.add("hidden");byId("route-result").classList.remove("hidden");
  const options=[{...data,label:"Primary route"},...(data.alternatives||[]).map((route,index)=>({...route,label:"Alternative "+(index+1)}))];
  const container=byId("route-alternatives");container.innerHTML="";
  container.classList.toggle("hidden",options.length<2);
  options.forEach((option,index)=>{
    const button=document.createElement("button");button.type="button";button.className="route-option-button"+(index===0?" is-active":"");
    button.setAttribute("aria-pressed",index===0?"true":"false");
    button.textContent=option.label+" · "+Math.round(option.distanceMetres)+" m · "+formatWalkingDuration(option.durationSeconds);
    button.addEventListener("click",()=>{
      container.querySelectorAll(".route-option-button").forEach(item=>{item.classList.remove("is-active");item.setAttribute("aria-pressed","false");});
      button.classList.add("is-active");button.setAttribute("aria-pressed","true");
      renderRouteOption(option,data.locations,gpsOrigin,data.notice);
    });
    container.appendChild(button);
  });
  renderRouteOption(options[0],data.locations,gpsOrigin,data.notice);
}
function clearRouteDetails(){clearRoute();byId("route-result").classList.add("hidden");byId("route-empty").classList.remove("hidden");byId("route-alternatives").classList.add("hidden");}

async function loadLocations(){
  try{
    const response=await fetch("/api/locations");if(!response.ok)throw new Error("Could not load campus locations.");
    campusLocations=await response.json();[fromSelect,toSelect,algorithmStart].forEach(setupAutocomplete);
    if(campusLocations.length){fromSelect.value="Sam Jonah Library";toSelect.value="Science Market";algorithmStart.value="Sam Jonah Library";}
    showCampusLocations();renderDirectory();renderSavedPlaces();applySharedLocationQuery();setNotice("Campus, nearby hostels and Cape Coast landmarks loaded. Search by name to choose a starting point or destination.");
    byId("map-subtitle").textContent=campusLocations.length+" campus, hostel and town places · 3D perspective";
  }catch(error){
    const offlinePackage = await readOfflinePackage();
    if (offlinePackage && Array.isArray(offlinePackage.locations)) {
      campusLocations = offlinePackage.locations;
      [fromSelect,toSelect,algorithmStart].forEach(setupAutocomplete);
      if(campusLocations.length){fromSelect.value="Sam Jonah Library";toSelect.value="Science Market";algorithmStart.value="Sam Jonah Library";}
      showCampusLocations();renderDirectory();renderSavedPlaces();applySharedLocationQuery();
      setNotice("Offline campus package loaded. Directory and campus markers are available; live walking directions and online map imagery still need internet.");
      byId("map-subtitle").textContent=campusLocations.length+" downloaded campus and nearby places · offline data";
      updateOfflinePackageControls(offlinePackage);
    } else {setNotice(error.message);setError(error.message);}
  }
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
    showRouteDetails(data,gpsOrigin);setNotice("A mapped pedestrian route was found and its endpoints passed the proximity check. Tilted 3D view remains active.");
  }catch(error){clearRouteDetails();setError(error.message);setNotice(error.message);}
  finally{button.disabled=false;button.innerHTML='Find walking route <span>→</span>';}
}

function renderAlgorithmSequence(items,algorithm) {
  const container=byId("algorithm-visual");if(!container)return;container.innerHTML="";
  const heading=document.createElement("div");heading.className="algorithm-visual-heading";heading.textContent=algorithm+" VISIT ORDER";container.appendChild(heading);
  const sequence=document.createElement("div");sequence.className="algorithm-sequence";
  (items||[]).forEach((item,index)=>{const chip=document.createElement("span");chip.className="algorithm-node";chip.style.animationDelay=(index*45)+"ms";chip.textContent=(index+1)+". "+item.name;sequence.appendChild(chip);});
  container.appendChild(sequence);
}
async function runTraversal(algorithm){
  const start=selectedLocationId(algorithmStart);if(!start){byId("algorithm-output").textContent="Choose a starting location from the suggestions.";return;}
  try{const response=await fetch("/api/traversal?algorithm="+algorithm+"&start="+encodeURIComponent(start));const data=await response.json();if(!response.ok)throw new Error(data.error||"Traversal failed.");
    const title=algorithm.toUpperCase()==="BFS"?"BREADTH-FIRST SEARCH":"DEPTH-FIRST SEARCH";
    byId("algorithm-output").textContent=title+"\nVisited "+data.visited.length+" connected location(s):\n"+data.visited.map(item=>item.name).join(" → ")+"\n\nThe traversal follows the illustrative connected campus graph.";
    renderAlgorithmSequence(data.visited,algorithm.toUpperCase());
  }catch(error){byId("algorithm-output").textContent=error.message;}
}
async function runDemo(){try{const response=await fetch("/api/demo");const data=await response.json();byId("algorithm-output").textContent=data.report;clearRoute();setNotice("Illustrative algorithm demo uses a separate sample graph, not verified UCC paths.");}catch(error){byId("algorithm-output").textContent=error.message;}}


let directoryOverride = null;
const savedPlaceKey = "ucc-smartroute-saved-places";
function readSavedPlaces() {
  try { const value=JSON.parse(localStorage.getItem(savedPlaceKey)||"[]"); return Array.isArray(value)?value:[]; }
  catch (_) { return []; }
}
function savePlace(id) {
  const saved=readSavedPlaces();
  const next=saved.includes(id)?saved.filter(item=>item!==id):[...saved,id];
  try { localStorage.setItem(savedPlaceKey,JSON.stringify(next)); } catch (_) { byId("nearby-status").textContent="This browser could not save places locally."; }
  renderDirectory();renderSavedPlaces();
}
function shareText(title,url) {
  if(navigator.share){navigator.share({title,text:title,url}).catch(()=>{});}
  else if(navigator.clipboard?.writeText){navigator.clipboard.writeText(url).then(()=>{byId("nearby-status").textContent="Link copied to clipboard.";}).catch(()=>{byId("nearby-status").textContent=url;});}
  else byId("nearby-status").textContent=url;
}
function createDirectoryItem(location,showDistance=false) {
  const row=document.createElement("article");row.className="directory-item";
  const main=document.createElement("div");main.className="directory-item-main";
  const name=document.createElement("span");name.className="directory-item-name";name.textContent=location.name;
  const meta=document.createElement("span");meta.className="directory-item-meta";
  const distance=showDistance&&Number.isFinite(Number(location.straightLineMetres))?" · "+Math.round(location.straightLineMetres)+" m straight-line":"";
  meta.textContent=(location.category||location.type||"Campus facility")+" · "+(location.area||"UCC campus")+distance;
  main.append(name,meta);
  const actions=document.createElement("div");actions.className="directory-item-actions";
  const makeButton=(label,handler,extra="")=>{const button=document.createElement("button");button.type="button";button.textContent=label;if(extra)button.className=extra;button.addEventListener("click",handler);actions.appendChild(button);};
  makeButton("Start",()=>{fromSelect.value=location.name;byId("journey-mode-manual").checked=true;updateJourneyMode();if(map)map.flyTo({center:[location.longitude,location.latitude],zoom:16.5,pitch:is3DView?55:0,duration:900});});
  makeButton("Destination",()=>{toSelect.value=location.name;map.flyTo({center:[location.longitude,location.latitude],zoom:16.5,pitch:is3DView?55:0,duration:900});});
  const saved=readSavedPlaces().includes(location.id);
  makeButton(saved?"★ Saved":"☆ Save",()=>savePlace(location.id),saved?"is-saved":"");
  makeButton("Share",()=>{const url=new URL(window.location.href);url.search="";url.searchParams.set("place",location.id);shareText("UCC SmartRoute · "+location.name,url.toString());});
  row.append(main,actions);return row;
}
function renderDirectory() {
  const container=byId("directory-list");if(!container)return;
  const search=(byId("directory-search").value||"").trim().toLocaleLowerCase();
  const category=byId("directory-category").value;
  const source=directoryOverride||campusLocations;
  const matches=source.filter(location=>(category==="all"||location.category===category)
    &&(!search||location.name.toLocaleLowerCase().includes(search)||(location.area||"").toLocaleLowerCase().includes(search)));
  container.innerHTML="";
  if(!matches.length){const empty=document.createElement("div");empty.className="directory-empty";empty.textContent="No places match this search. Try another name or category.";container.appendChild(empty);return;}
  matches.forEach(location=>container.appendChild(createDirectoryItem(location,Boolean(directoryOverride))));
}
function renderSavedPlaces() {
  const container=byId("saved-list");if(!container)return;
  const ids=readSavedPlaces();container.innerHTML="";
  const places=ids.map(id=>campusLocations.find(location=>location.id===id)).filter(Boolean);
  if(!places.length){const empty=document.createElement("div");empty.className="directory-empty";empty.textContent="Save places from the directory and they will appear here on this device.";container.appendChild(empty);return;}
  places.forEach(location=>container.appendChild(createDirectoryItem(location)));
}
async function findNearbyPlaces() {
  const button=byId("find-nearby");button.disabled=true;button.textContent="Finding nearby places…";
  try {
    if(!navigator.geolocation)throw new Error("This browser does not support location sharing.");
    const position=await new Promise((resolve,reject)=>navigator.geolocation.getCurrentPosition(resolve,reject,{enableHighAccuracy:true,timeout:15000,maximumAge:60000}));
    const response=await fetch("/api/nearby?lat="+encodeURIComponent(position.coords.latitude)+"&lon="+encodeURIComponent(position.coords.longitude)+"&limit=12");
    const data=await response.json();if(!response.ok)throw new Error(data.error||"Could not find nearby places.");
    directoryOverride=data.results||[];byId("directory-search").value="";byId("directory-category").value="all";
    byId("nearby-status").textContent="Nearest listed places to your current position. Distances are straight-line estimates, not walking distances.";
    renderDirectory();
  } catch(error) { byId("nearby-status").textContent=error.message; }
  finally {button.disabled=false;button.textContent="Find places near me";}
}
function applySharedLocationQuery() {
  const params=new URLSearchParams(window.location.search);
  const place=params.get("place"),from=params.get("from"),to=params.get("to");
  const find=id=>campusLocations.find(location=>location.id===id);
  if(place){const location=find(place);if(location){toSelect.value=location.name;if(map)map.flyTo({center:[location.longitude,location.latitude],zoom:16.5,pitch:is3DView?55:0,duration:0});}}
  if(from&&to){const origin=find(from),destination=find(to);if(origin&&destination){fromSelect.value=origin.name;toSelect.value=destination.name;}}
}
async function shareCurrentRoute() {
  if(byId("journey-mode-gps").checked){byId("geometry-note").textContent="GPS-origin routes cannot be shared as a fixed route. Switch to a selected campus starting point to share a route.";return;}
  const from=selectedLocationId(fromSelect),to=selectedLocationId(toSelect);
  if(!from||!to){byId("geometry-note").textContent="To share a route, choose both a saved campus starting point and destination. GPS-origin routes cannot be shared as a fixed route.";return;}
  const url=new URL(window.location.href);url.search="";url.searchParams.set("from",from);url.searchParams.set("to",to);
  shareText("UCC SmartRoute walking directions",url.toString());
}
async function runDijkstra() {
  const from=selectedLocationId(fromSelect),to=selectedLocationId(toSelect);
  if(!from||!to){byId("algorithm-output").textContent="Choose a starting point and destination in Directions first.";return;}
  try {
    const response=await fetch("/api/shortest-path?from="+encodeURIComponent(from)+"&to="+encodeURIComponent(to));
    const data=await response.json();if(!response.ok)throw new Error(data.error||"Dijkstra could not find a path.");
    byId("algorithm-output").textContent="DIJKSTRA · WEIGHTED GRAPH\n"+data.locations.map((item,index)=>(index+1)+". "+item.name).join("\n")
      +"\n\nTotal graph weight: "+Math.round(data.totalWeightMetres)+" m\n\nIMPORTANT: "+data.dataStatus+". This algorithm result is a classroom graph demonstration, not the mapped walking route.";
    renderAlgorithmSequence(data.locations,"DIJKSTRA");
  } catch(error) {byId("algorithm-output").textContent=error.message+"\n\nThe current graph may not contain a verified connection between these locations.";}
}

const OFFLINE_DB_NAME = "ucc-smartroute-offline";
const OFFLINE_DB_VERSION = 1;
const OFFLINE_STORE = "packages";
const OFFLINE_PACKAGE_KEY = "ucc-campus";

function openOfflineDatabase() {
  return new Promise((resolve,reject) => {
    if (!("indexedDB" in window)) { reject(new Error("This browser does not support offline package storage.")); return; }
    const request = indexedDB.open(OFFLINE_DB_NAME, OFFLINE_DB_VERSION);
    request.onupgradeneeded = () => {
      const database = request.result;
      if (!database.objectStoreNames.contains(OFFLINE_STORE)) database.createObjectStore(OFFLINE_STORE);
    };
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error || new Error("Could not open offline storage."));
  });
}
async function writeOfflinePackage(packageData) {
  const database = await openOfflineDatabase();
  try {
    await new Promise((resolve,reject) => {
      const transaction = database.transaction(OFFLINE_STORE,"readwrite");
      transaction.objectStore(OFFLINE_STORE).put(packageData,OFFLINE_PACKAGE_KEY);
      transaction.oncomplete = resolve;
      transaction.onerror = () => reject(transaction.error || new Error("Could not save offline package."));
      transaction.onabort = () => reject(transaction.error || new Error("Offline package save was cancelled."));
    });
  } finally { database.close(); }
}
async function readOfflinePackage() {
  try {
    const database = await openOfflineDatabase();
    try {
      return await new Promise((resolve,reject) => {
        const request = database.transaction(OFFLINE_STORE,"readonly").objectStore(OFFLINE_STORE).get(OFFLINE_PACKAGE_KEY);
        request.onsuccess = () => resolve(request.result || null);
        request.onerror = () => reject(request.error);
      });
    } finally { database.close(); }
  } catch (error) { console.warn("Offline package storage unavailable:",error); return null; }
}
async function deleteOfflinePackage() {
  const database = await openOfflineDatabase();
  try {
    await new Promise((resolve,reject) => {
      const transaction = database.transaction(OFFLINE_STORE,"readwrite");
      transaction.objectStore(OFFLINE_STORE).delete(OFFLINE_PACKAGE_KEY);
      transaction.oncomplete = resolve;
      transaction.onerror = () => reject(transaction.error || new Error("Could not remove offline package."));
    });
  } finally { database.close(); }
}
function updateOfflinePackageControls(packageData) {
  const downloadButton=byId("download-offline-package");
  const removeButton=byId("remove-offline-package");
  if (!downloadButton || !removeButton) return;
  if (packageData) {
    downloadButton.textContent="Update UCC offline package";
    removeButton.classList.remove("hidden");
    const manifest=packageData.manifest||{};
    setNotice("UCC offline package saved · "+(manifest.locationCount||packageData.locations.length)+" places · "+(manifest.edgeCount||packageData.edges?.length||0)+" graph connections. Map imagery and live pedestrian directions remain online features.");
  } else {
    downloadButton.textContent="Download UCC offline package";
    removeButton.classList.add("hidden");
  }
}
async function downloadOfflinePackage() {
  const button=byId("download-offline-package");
  button.disabled=true;button.textContent="Preparing package…";
  try {
    const response=await fetch("/api/offline-package",{cache:"no-store"});
    if(!response.ok) throw new Error("The UCC offline package could not be downloaded. Check your connection and try again.");
    const packageData=await response.json();
    if(!packageData.manifest || packageData.manifest.packageId!=="ucc-campus" || packageData.manifest.schemaVersion!==1
      || !Array.isArray(packageData.locations) || !Array.isArray(packageData.edges)
      || packageData.locations.length!==packageData.manifest.locationCount
      || packageData.edges.length!==packageData.manifest.edgeCount) {
      throw new Error("The downloaded campus package failed validation. Your previous saved package has been kept.");
    }
    await writeOfflinePackage(packageData);
    updateOfflinePackageControls(packageData);
    setNotice("UCC offline package saved on this device: "+packageData.locations.length+" places and "+packageData.edges.length+" graph connections. Graph weights are demonstration data; live walking directions and map imagery still require internet.");
  } catch(error) { setNotice(error.message); }
  finally { button.disabled=false; const saved=await readOfflinePackage();button.textContent=saved?"Update UCC offline package":"Download UCC offline package"; }
}
async function initialiseOfflinePackageControls() {
  const saved=await readOfflinePackage();
  updateOfflinePackageControls(saved);
  byId("download-offline-package").addEventListener("click",downloadOfflinePackage);
  byId("remove-offline-package").addEventListener("click",async()=>{
    try { await deleteOfflinePackage();updateOfflinePackageControls(null);setNotice("The UCC offline package has been removed from this device."); }
    catch(error) { setNotice(error.message); }
  });
}

let deferredInstallPrompt=null;
window.addEventListener("beforeinstallprompt",event=>{
  event.preventDefault();deferredInstallPrompt=event;
  const button=byId("install-app");if(button)button.classList.remove("hidden");
});
byId("install-app").addEventListener("click",async()=>{
  if(!deferredInstallPrompt)return;
  deferredInstallPrompt.prompt();
  await deferredInstallPrompt.userChoice;
  deferredInstallPrompt=null;byId("install-app").classList.add("hidden");
});
window.addEventListener("appinstalled",()=>{byId("install-app").classList.add("hidden");setNotice("UCC SmartRoute has been installed on this device.");});
window.addEventListener("offline",()=>setNotice("Offline mode: the cached campus directory and saved places remain available. Map imagery and live walking routes need an internet connection."));
window.addEventListener("online",()=>setNotice("Connection restored. Live map and walking directions are available again."));

function registerOfflineSupport() {
  if("serviceWorker" in navigator && (location.protocol==="https:"||location.hostname==="localhost")) {
    navigator.serviceWorker.register("/service-worker.js").catch(error=>console.warn("Offline support unavailable:",error));
  }
}

byId("find-route").addEventListener("click",findRoute);
byId("map-view-toggle").addEventListener("click",updateMapView);
byId("satellite-toggle").addEventListener("click", () => setSatelliteMode(!satelliteMode));
const updateJourneyMode=()=>byId("from-field").classList.toggle("hidden",byId("journey-mode-gps").checked);
byId("journey-mode-gps").addEventListener("change",updateJourneyMode);byId("journey-mode-manual").addEventListener("change",updateJourneyMode);
byId("swap").addEventListener("click",()=>{const value=fromSelect.value;fromSelect.value=toSelect.value;toSelect.value=value;});
byId("run-bfs").addEventListener("click",()=>runTraversal("bfs"));byId("run-dfs").addEventListener("click",()=>runTraversal("dfs"));byId("run-demo").addEventListener("click",runDemo);
byId("run-dijkstra").addEventListener("click",runDijkstra);
byId("directory-search").addEventListener("input",()=>{directoryOverride=null;renderDirectory();});
byId("directory-category").addEventListener("change",()=>{directoryOverride=null;renderDirectory();});
byId("find-nearby").addEventListener("click",findNearbyPlaces);
byId("share-route").addEventListener("click",shareCurrentRoute);
document.addEventListener("click",event=>{if(!event.target.closest(".autocomplete"))document.querySelectorAll(".suggestions.open").forEach(menu=>menu.classList.remove("open"));});
try { initMap(); } catch(error) { console.warn("Interactive map unavailable; keeping the campus directory available.",error); setNotice("Map imagery is unavailable. You can still browse cached campus places and saved locations."); }
initialiseOfflinePackageControls();
loadLocations();
registerOfflineSupport();
