package gh.ucc.smartroute;

import gh.ucc.smartroute.data.CampusDataLoader;
import gh.ucc.smartroute.data.RouteGeometryLoader;
import gh.ucc.smartroute.demo.AlgorithmDemo;
import gh.ucc.smartroute.graph.WeightedGraph;
import gh.ucc.smartroute.model.Location;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.web.WebView;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class App extends Application {
    private WeightedGraph graph;
    private Map<String, List<RouteGeometryLoader.Coordinate>> routeGeometry;
    private WebView mapView;
    private Label statusLabel;
    private Label routeDistance;
    private VBox routeSteps;
    private TextArea algorithmOutput;
    private ComboBox<Location> startPicker;
    private ComboBox<Location> destinationPicker;
    private List<Location> locations;

    private static final String APP_STYLE = """
        -fx-font-family: 'Segoe UI', Arial;
        -fx-background-color: #f3f6fb;
        """;
    private static final String PRIMARY_BUTTON = """
        -fx-background-color: #145dcc; -fx-text-fill: white; -fx-font-weight: bold;
        -fx-background-radius: 9; -fx-padding: 11 16 11 16; -fx-cursor: hand;
        """;
    private static final String SECONDARY_BUTTON = """
        -fx-background-color: #eaf1fb; -fx-text-fill: #174477; -fx-font-weight: bold;
        -fx-background-radius: 8; -fx-padding: 9 12 9 12; -fx-cursor: hand;
        """;

    @Override
    public void start(Stage stage) {
        try {
            graph = CampusDataLoader.loadFromResources();
            routeGeometry = RouteGeometryLoader.loadFromResources(graph);
        } catch (IOException exception) {
            showStartupError(exception);
            return;
        }

        locations = List.copyOf(graph.getLocations());
        mapView = new WebView();
        mapView.setMinSize(0, 0);
        mapView.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        mapView.getEngine().load(getClass().getResource("/map.html").toExternalForm());
        mapView.getEngine().getLoadWorker().stateProperty().addListener((obs, oldState, newState) -> {
            if (newState == javafx.concurrent.Worker.State.SUCCEEDED) renderMarkers();
        });

        startPicker = locationPicker("Choose starting point");
        destinationPicker = locationPicker("Choose destination");
        if (!locations.isEmpty()) {
            startPicker.getSelectionModel().selectFirst();
            destinationPicker.getSelectionModel().selectLast();
        }

        BorderPane root = new BorderPane();
        root.setStyle(APP_STYLE);
        root.setTop(buildHeader());
        root.setLeft(buildSidebar());
        root.setCenter(buildMapArea());

        Scene scene = new Scene(root, 1440, 900);
        stage.setTitle("UCC SmartRoute | Campus Navigation");
        stage.setMinWidth(1050);
        stage.setMinHeight(700);
        stage.setScene(scene);
        stage.show();

        mapView.widthProperty().addListener((obs, oldWidth, newWidth) -> refreshMapSize());
        mapView.heightProperty().addListener((obs, oldHeight, newHeight) -> refreshMapSize());
        Platform.runLater(this::refreshMapSize);
    }

    private HBox buildHeader() {
        Label brand = new Label("UCC");
        brand.setStyle("-fx-font-size: 20px; -fx-font-weight: 900; -fx-text-fill: white; -fx-background-color: #145dcc; -fx-background-radius: 10; -fx-padding: 8 12;");
        VBox titles = new VBox(2,
                styledLabel("SmartRoute", 19, "#142b46", true),
                styledLabel("UNIVERSITY OF CAPE COAST CAMPUS NAVIGATION", 9, "#64748b", true));
        HBox header = new HBox(12, brand, titles);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(15, 22, 15, 22));
        header.setStyle("-fx-background-color: white; -fx-border-color: #e4eaf2; -fx-border-width: 0 0 1 0;");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label live = new Label("●  CAMPUS MAP");
        live.setStyle("-fx-text-fill: #176b45; -fx-background-color: #e8f6ee; -fx-background-radius: 20; -fx-padding: 7 12; -fx-font-size: 10px; -fx-font-weight: bold;");
        header.getChildren().addAll(spacer, live);
        return header;
    }

    private VBox buildSidebar() {
        VBox sidebar = new VBox(14);
        sidebar.setPadding(new Insets(18));
        sidebar.setPrefWidth(355);
        sidebar.setMinWidth(320);
        sidebar.setMaxWidth(390);
        sidebar.setStyle("-fx-background-color: #f8faff; -fx-border-color: #e4eaf2; -fx-border-width: 0 1 0 0;");

        VBox intro = new VBox(5,
                styledLabel("Find your way around UCC", 20, "#142b46", true),
                styledLabel("Choose two campus locations to calculate the shortest verified walking route.", 12, "#64748b", false));
        intro.getChildren().get(1).setStyle("-fx-font-size: 12px; -fx-text-fill: #64748b;");
        ((Label) intro.getChildren().get(1)).setWrapText(true);

        VBox searchCard = card();
        searchCard.getChildren().addAll(
                sectionLabel("PLAN A JOURNEY"),
                fieldLabel("STARTING POINT"),
                startPicker,
                fieldLabel("DESTINATION"),
                destinationPicker
        );
        startPicker.setMaxWidth(Double.MAX_VALUE);
        destinationPicker.setMaxWidth(Double.MAX_VALUE);
        Button swapButton = new Button("↕  Swap locations");
        swapButton.setStyle(SECONDARY_BUTTON);
        swapButton.setOnAction(e -> {
            Location current = startPicker.getValue();
            startPicker.setValue(destinationPicker.getValue());
            destinationPicker.setValue(current);
            String startText = startPicker.getEditor().getText();
            startPicker.getEditor().setText(destinationPicker.getEditor().getText());
            destinationPicker.getEditor().setText(startText);
        });
        Button findButton = new Button("Find shortest route  →");
        findButton.setMaxWidth(Double.MAX_VALUE);
        findButton.setStyle(PRIMARY_BUTTON);
        findButton.setOnAction(e -> findRoute(resolveLocation(startPicker), resolveLocation(destinationPicker)));
        searchCard.getChildren().addAll(swapButton, findButton);

        VBox resultCard = card();
        HBox resultHeading = new HBox(8, sectionLabel("ROUTE DETAILS"));
        Region resultSpacer = new Region();
        HBox.setHgrow(resultSpacer, Priority.ALWAYS);
        Button clearButton = new Button("Clear");
        clearButton.setStyle("-fx-background-color: transparent; -fx-text-fill: #64748b; -fx-font-size: 11px;");
        clearButton.setOnAction(e -> clearRouteDetails());
        resultHeading.getChildren().addAll(resultSpacer, clearButton);
        routeDistance = styledLabel("No route selected", 14, "#142b46", true);
        routeSteps = new VBox(8);
        Label routeHint = styledLabel("Your route instructions will appear here after a connected destination is selected.", 11, "#64748b", false);
        routeHint.setWrapText(true);
        resultCard.getChildren().addAll(resultHeading, routeDistance, new Separator(), routeSteps, routeHint);

        VBox algorithmCard = card();
        algorithmCard.getChildren().add(sectionLabel("ALGORITHM LAB"));
        Label algorithmDescription = styledLabel("Explore how graph traversal works on the campus network, or run the separate sample demonstration.", 11, "#64748b", false);
        algorithmDescription.setWrapText(true);
        HBox traversalButtons = new HBox(8);
        Button bfsButton = new Button("Run BFS");
        bfsButton.setStyle(SECONDARY_BUTTON);
        bfsButton.setOnAction(e -> showTraversal(resolveLocation(startPicker), true));
        Button dfsButton = new Button("Run DFS");
        dfsButton.setStyle(SECONDARY_BUTTON);
        dfsButton.setOnAction(e -> showTraversal(resolveLocation(startPicker), false));
        traversalButtons.getChildren().addAll(bfsButton, dfsButton);
        Button demoButton = new Button("Run algorithm demonstration");
        demoButton.setMaxWidth(Double.MAX_VALUE);
        demoButton.setStyle(PRIMARY_BUTTON);
        demoButton.setOnAction(e -> showAlgorithmDemo());
        algorithmOutput = new TextArea("Select an algorithm to see its output.");
        algorithmOutput.setEditable(false);
        algorithmOutput.setWrapText(true);
        algorithmOutput.setPrefRowCount(5);
        algorithmOutput.setStyle("-fx-control-inner-background: #f5f8fc; -fx-font-family: 'Consolas'; -fx-font-size: 10px; -fx-border-color: #e4eaf2; -fx-border-radius: 7;");
        algorithmCard.getChildren().addAll(algorithmDescription, traversalButtons, demoButton, algorithmOutput);

        statusLabel = styledLabel("Ready. Campus locations are loaded; verified walking connections are still being collected.", 11, "#64748b", false);
        statusLabel.setWrapText(true);
        VBox statusCard = card();
        statusCard.setStyle("-fx-background-color: #eef4fc; -fx-background-radius: 12; -fx-border-color: #dce8f6; -fx-border-radius: 12;");
        statusCard.getChildren().addAll(sectionLabel("SYSTEM STATUS"), statusLabel);

        sidebar.getChildren().addAll(intro, searchCard, resultCard, algorithmCard, statusCard);
        ScrollPane scroll = new ScrollPane(sidebar);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background: #f8faff; -fx-background-color: #f8faff; -fx-border-color: transparent;");
        VBox wrapper = new VBox(scroll);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        return wrapper;
    }

    private StackPane buildMapArea() {
        StackPane mapArea = new StackPane(mapView);
        mapArea.setPadding(new Insets(14));
        mapArea.setStyle("-fx-background-color: #edf2f8;");
        mapView.setStyle("-fx-background-color: white;");
        return mapArea;
    }

    private VBox card() {
        VBox box = new VBox(10);
        box.setPadding(new Insets(14));
        box.setStyle("-fx-background-color: white; -fx-background-radius: 12; -fx-border-color: #e5ebf3; -fx-border-radius: 12;");
        return box;
    }

    private Label sectionLabel(String text) {
        return styledLabel(text, 10, "#64748b", true);
    }

    private Label fieldLabel(String text) {
        return styledLabel(text, 9, "#52657c", true);
    }

    private Label styledLabel(String text, int size, String color, boolean bold) {
        Label label = new Label(text);
        label.setStyle("-fx-font-size: " + size + "px; -fx-text-fill: " + color + ";" + (bold ? " -fx-font-weight: bold;" : ""));
        return label;
    }

    private ComboBox<Location> locationPicker(String prompt) {
        ComboBox<Location> picker = new ComboBox<>(FXCollections.observableArrayList(locations));
        picker.setEditable(true);
        picker.setPromptText(prompt);
        picker.setPrefHeight(40);
        picker.setConverter(new StringConverter<>() {
            @Override public String toString(Location location) {
                return location == null ? "" : location.name();
            }
            @Override public Location fromString(String value) { return findLocation(value); }
        });
        picker.setOnAction(e -> {
            Location match = findLocation(picker.getEditor().getText());
            if (match != null) picker.setValue(match);
        });
        picker.setStyle("-fx-background-radius: 8; -fx-border-radius: 8;");
        return picker;
    }

    private Location findLocation(String text) {
        if (text == null || text.isBlank()) return null;
        return locations.stream().filter(location -> location.name().equalsIgnoreCase(text.trim())
                || location.id().equalsIgnoreCase(text.trim())).findFirst().orElse(null);
    }

    private Location resolveLocation(ComboBox<Location> picker) {
        Location selected = picker.getValue();
        if (selected != null) return selected;
        return findLocation(picker.getEditor().getText());
    }

    private void renderMarkers() {
        String markers = graph.getLocations().stream()
                .map(location -> String.format(
                        "{id:'%s',name:'%s',lat:%s,lon:%s}",
                        jsEscape(location.id()), jsEscape(location.name()),
                        location.latitude(), location.longitude()))
                .collect(Collectors.joining(","));
        mapView.getEngine().executeScript("showLocations([" + markers + "])");
    }

    private void findRoute(Location start, Location end) {
        if (start == null || end == null) {
            setStatus("Choose a valid starting point and destination from the location list.");
            return;
        }
        if (start.id().equals(end.id())) {
            mapView.getEngine().executeScript("clearRoute()");
            routeDistance.setText("You are already at your destination");
            routeSteps.getChildren().setAll(styledLabel(start.name(), 12, "#176b45", true));
            setStatus("Starting point and destination are the same.");
            return;
        }

        var route = graph.shortestPath(start.id(), end.id());
        if (route.isEmpty()) {
            mapView.getEngine().executeScript("clearRoute()");
            routeDistance.setText("No verified route available");
            routeSteps.getChildren().setAll(styledLabel("No verified pedestrian connection currently links these locations.", 11, "#9a4b16", false));
            setStatus("No route found. The group must verify the walking connection and distance before adding it to the campus graph.");
            return;
        }

        List<Location> path = route.get().locations();
        List<RouteGeometryLoader.Coordinate> points = new ArrayList<>();
        points.add(new RouteGeometryLoader.Coordinate(path.get(0).latitude(), path.get(0).longitude()));
        int detailedSegments = 0;
        for (int i = 0; i < path.size() - 1; i++) {
            Location from = path.get(i);
            Location to = path.get(i + 1);
            List<RouteGeometryLoader.Coordinate> segment = routeGeometry.get(RouteGeometryLoader.key(from.id(), to.id()));
            if (segment != null && !segment.isEmpty()) {
                points.addAll(segment);
                detailedSegments++;
            }
            points.add(new RouteGeometryLoader.Coordinate(to.latitude(), to.longitude()));
        }
        String coordinates = points.stream()
                .map(point -> String.format(java.util.Locale.ROOT, "[%s,%s]", point.latitude(), point.longitude()))
                .collect(Collectors.joining(","));
        mapView.getEngine().executeScript("drawRoute([" + coordinates + "])");

        routeDistance.setText(String.format(java.util.Locale.ROOT, "%.0f metres · %d stops", route.get().totalDistanceMetres(), path.size()));
        List<Node> nodes = new ArrayList<>();
        for (int i = 0; i < path.size(); i++) {
            Location location = path.get(i);
            String prefix = i == 0 ? "START" : (i == path.size() - 1 ? "DESTINATION" : "WAYPOINT " + i);
            nodes.add(new Node(location.name(), prefix));
        }
        routeSteps.getChildren().clear();
        for (int i = 0; i < nodes.size(); i++) {
            Node node = nodes.get(i);
            HBox item = new HBox(9, styledLabel(i == 0 ? "●" : (i == nodes.size() - 1 ? "◎" : "○"), 14, "#145dcc", true),
                    new VBox(2, styledLabel(node.name, 11, "#243b53", true), styledLabel(node.kind, 8, "#8291a4", true)));
            item.setAlignment(Pos.CENTER_LEFT);
            routeSteps.getChildren().add(item);
            if (i < nodes.size() - 1) {
                Label connector = styledLabel("│", 10, "#a8b8ca", false);
                connector.setPadding(new Insets(0, 0, 0, 4));
                routeSteps.getChildren().add(connector);
            }
        }
        String geometryNote = detailedSegments == path.size() - 1
                ? "GPS walkway geometry shown."
                : "Some segments are illustrative straight lines until verified GPS geometry is supplied.";
        setStatus("Shortest verified graph route found. " + geometryNote);
    }

    private record Node(String name, String kind) {}

    private void showTraversal(Location start, boolean breadthFirst) {
        if (start == null) {
            setStatus("Choose a valid starting location before running a traversal.");
            return;
        }
        List<Location> order = breadthFirst ? graph.breadthFirstSearch(start.id()) : graph.depthFirstSearch(start.id());
        String names = order.stream().map(Location::name).collect(Collectors.joining(" → "));
        algorithmOutput.setText((breadthFirst ? "BREADTH-FIRST SEARCH (BFS)" : "DEPTH-FIRST SEARCH (DFS)")
                + "\nStart: " + start.name() + "\nVisited " + order.size() + " connected location(s):\n" + names
                + "\n\nOnly locations connected in the current campus graph are visited.");
        setStatus((breadthFirst ? "BFS" : "DFS") + " completed on the current campus graph.");
    }

    private void showAlgorithmDemo() {
        mapView.getEngine().executeScript("clearRoute()");
        algorithmOutput.setText(AlgorithmDemo.createReport());
        setStatus("Algorithm demonstration uses a separate illustrative graph; it does not represent verified UCC walking routes.");
    }

    private void clearRouteDetails() {
        mapView.getEngine().executeScript("clearRoute()");
        routeDistance.setText("No route selected");
        routeSteps.getChildren().clear();
        setStatus("Route cleared. Choose a starting point and destination to plan another journey.");
    }

    private void setStatus(String message) {
        statusLabel.setText(message);
    }

    private void refreshMapSize() {
        if (mapView != null && mapView.getEngine().getLoadWorker().getState()
                == javafx.concurrent.Worker.State.SUCCEEDED) {
            mapView.getEngine().executeScript("invalidateMapSize()");
        }
    }

    private String jsEscape(String value) {
        return value.replace("\\", "\\\\").replace("'", "\\'");
    }

    private void showStartupError(Exception exception) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("UCC SmartRoute");
        alert.setHeaderText("Could not load campus data");
        alert.setContentText(exception.getMessage());
        alert.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
