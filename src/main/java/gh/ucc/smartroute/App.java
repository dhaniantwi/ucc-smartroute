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
    private Label status;

    @Override
    public void start(Stage stage) {
        try {
            graph = CampusDataLoader.loadFromResources();
            routeGeometry = RouteGeometryLoader.loadFromResources(graph);
        } catch (IOException exception) {
            showStartupError(exception);
            return;
        }

        mapView = new WebView();
        mapView.setMinSize(0, 0);
        mapView.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        mapView.getEngine().load(getClass().getResource("/map.html").toExternalForm());
        mapView.getEngine().getLoadWorker().stateProperty().addListener((obs, oldState, newState) -> {
            if (newState == javafx.concurrent.Worker.State.SUCCEEDED) renderMarkers();
        });

        ComboBox<Location> startBox = locationPicker();
        ComboBox<Location> endBox = locationPicker();
        List<Location> locations = List.copyOf(graph.getLocations());
        startBox.setItems(FXCollections.observableArrayList(locations));
        endBox.setItems(FXCollections.observableArrayList(locations));
        if (!locations.isEmpty()) {
            startBox.getSelectionModel().selectFirst();
            endBox.getSelectionModel().selectLast();
        }

        Button routeButton = new Button("Find shortest route");
        routeButton.setDefaultButton(true);
        routeButton.setOnAction(event -> findRoute(startBox.getValue(), endBox.getValue()));

        Button bfsButton = new Button("Show BFS");
        bfsButton.setOnAction(event -> showTraversal(startBox.getValue(), true));
        Button dfsButton = new Button("Show DFS");
        dfsButton.setOnAction(event -> showTraversal(startBox.getValue(), false));

        Button demoButton = new Button("Algorithm demo");
        demoButton.setTooltip(new Tooltip("Run Dijkstra, BFS and DFS on a separate illustrative sample graph"));
        demoButton.setOnAction(event -> {
            mapView.getEngine().executeScript("clearRoute()");
            status.setText(AlgorithmDemo.createReport());
        });

        status = new Label("Campus markers loaded. Pedestrian connections still need verification.");
        status.setWrapText(true);

        HBox controls = new HBox(10,
                new Label("From:"), startBox,
                new Label("To:"), endBox,
                routeButton, bfsButton, dfsButton, demoButton);
        controls.setPadding(new Insets(12));
        controls.setStyle("-fx-background-color: #f4f7fb;");

        BorderPane root = new BorderPane();
        root.setTop(controls);
        root.setCenter(mapView);
        root.setBottom(status);
        BorderPane.setMargin(status, new Insets(10));

        stage.setTitle("UCC SmartRoute — Group 28");
        stage.setScene(new Scene(root, 1200, 760));
        stage.show();

        mapView.widthProperty().addListener((obs, oldWidth, newWidth) -> refreshMapSize());
        mapView.heightProperty().addListener((obs, oldHeight, newHeight) -> refreshMapSize());
        Platform.runLater(this::refreshMapSize);
    }

    private void refreshMapSize() {
        if (mapView != null && mapView.getEngine().getLoadWorker().getState()
                == javafx.concurrent.Worker.State.SUCCEEDED) {
            mapView.getEngine().executeScript("invalidateMapSize()");
        }
    }

    private ComboBox<Location> locationPicker() {
        ComboBox<Location> picker = new ComboBox<>();
        picker.setPrefWidth(190);
        picker.setConverter(new StringConverter<>() {
            @Override public String toString(Location location) {
                return location == null ? "" : location.name();
            }
            @Override public Location fromString(String value) { return null; }
        });
        return picker;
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
            status.setText("Select both a starting point and a destination.");
            return;
        }
        var route = graph.shortestPath(start.id(), end.id());
        if (route.isEmpty()) {
            status.setText("No verified pedestrian route is available between "
                    + start.name() + " and " + end.name()
                    + ". The team must confirm the walkway and distance before adding a graph edge.");
            mapView.getEngine().executeScript("clearRoute()");
            return;
        }

        List<Location> path = route.get().locations();
        List<RouteGeometryLoader.Coordinate> points = new ArrayList<>();
        points.add(new RouteGeometryLoader.Coordinate(path.get(0).latitude(), path.get(0).longitude()));
        int detailedSegments = 0;
        for (int i = 0; i < path.size() - 1; i++) {
            Location from = path.get(i);
            Location to = path.get(i + 1);
            List<RouteGeometryLoader.Coordinate> segment =
                    routeGeometry.get(RouteGeometryLoader.key(from.id(), to.id()));
            if (segment != null && !segment.isEmpty()) {
                points.addAll(segment);
                detailedSegments++;
            }
            points.add(new RouteGeometryLoader.Coordinate(to.latitude(), to.longitude()));
        }

        String coordinates = points.stream()
                .map(point -> String.format("[%s,%s]", point.latitude(), point.longitude()))
                .collect(Collectors.joining(","));
        mapView.getEngine().executeScript("drawRoute([" + coordinates + "])");

        String names = path.stream().map(Location::name).collect(Collectors.joining(" → "));
        String geometryNote = detailedSegments == path.size() - 1
                ? "GPS walkway geometry shown."
                : "Some segments use straight-line display until GPS geometry is supplied.";
        status.setText(String.format("Shortest verified route: %s | Total distance: %.0f m | %s",
                names, route.get().totalDistanceMetres(), geometryNote));
    }

    private void showTraversal(Location start, boolean breadthFirst) {
        if (start == null) {
            status.setText("Select a starting location first.");
            return;
        }
        List<Location> order = breadthFirst
                ? graph.breadthFirstSearch(start.id())
                : graph.depthFirstSearch(start.id());
        String names = order.stream().map(Location::name).collect(Collectors.joining(" → "));
        status.setText((breadthFirst ? "BFS" : "DFS") + " traversal from " + start.name()
                + ": " + names + ". Only connected locations are visited.");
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