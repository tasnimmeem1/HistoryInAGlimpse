package org.example.historyinaglimpse;

import javafx.animation.Animation;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Rectangle2D;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;

/**
 * Native JavaFX desktop demo: an original timeline overview and animated story.
 */
public class HistoryInAGlimpseApplication extends Application {
    private final BorderPane root = new BorderPane();
    private final ScrollPane chartScroll = new ScrollPane();
    private final Pane chart = new Pane();
    private javafx.scene.layout.HBox timelineToolbar;
    private double zoom = .65;
    private ScenePlayback playback;
    private Animation storyAnimation;
    private NewtonLawsView newtonView;
    private WattCondenserView wattView;
    private ModernBatchView modernView;
    private Navigator navigator;

    private Image asset(String name) {
        var url = getClass().getResource("/images/" + name);
        if (url == null) throw new IllegalStateException("Missing image: " + name);
        Image image = new Image(url.toExternalForm());
        if (image.isError()) throw new IllegalStateException("Cannot read image: " + name, image.getException());
        return image;
    }

    @Override
    public void start(Stage stage) {
        navigator = new Navigator(root, this::stopAnimation);
        registerFeatures();
        buildOriginalChart();
        chartScroll.setContent(new Group(new Group(chart)));
        chartScroll.setPannable(true);
        chartScroll.viewportBoundsProperty().addListener((o, a, b) -> {
            if (root.getCenter() == chartScroll && b.getHeight() > 0) fitChartHeight();
        });
        chartScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.ALWAYS);
        chartScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        showSplash();
        Scene scene = new Scene(root, 1200, 780);
        scene.getStylesheets().add(getClass().getResource("/chart.css").toExternalForm());
        Theme.apply(scene);
        GoogleSignIn.useBrowser(url -> getHostServices().showDocument(url));
        stage.setTitle("History in a Glimpse");
        stage.setScene(scene);
        stage.setMinWidth(640);
        stage.setMinHeight(480);
        stage.setOnCloseRequest(e -> stopAnimation());
        stage.setMaximized(true);
        stage.show();
    }

    private void showSplash() {
        stopAnimation();
        Label title = new Label("History in a Glimpse");
        title.getStyleClass().add("splash-title");
        title.setWrapText(true);
        title.setMaxWidth(850);
        title.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        Label subtitle = new Label("Explore history through illustrated stories");
        subtitle.getStyleClass().add("splash-subtitle");
        subtitle.setWrapText(true);
        subtitle.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        Separator divider = new Separator();
        divider.setMaxWidth(240);
        Label credit = new Label("Inspired by Sebastian C. Adams");
        credit.getStyleClass().add("splash-credit");
        credit.setWrapText(true);
        credit.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        Label chartName = new Label("Synchronological Chart of Universal History");
        chartName.setWrapText(true);
        chartName.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        for (Label label : java.util.List.of(title, subtitle, credit, chartName)) {
            label.setAlignment(javafx.geometry.Pos.CENTER);
            label.setMinWidth(0);
        }
        Hyperlink reference = new Hyperlink("View the historical inspiration");
        reference.setOnAction(e -> getHostServices().showDocument("https://www.davidrumsey.com/blog/2012/3/28/timeline-maps"));
        Button enter = button("Explore history", () -> {
            if (Session.loggedIn()) navigator.mainMenu();
            else navigator.login();
        });
        enter.setId("enter-history");
        enter.setDefaultButton(true);
        enter.getStyleClass().add("splash-enter");
        VBox content = new VBox(22, title, subtitle, divider, credit, chartName, reference, enter);
        content.setAlignment(javafx.geometry.Pos.CENTER);
        content.setPadding(new Insets(60));
        content.setMaxWidth(1000);
        content.getStyleClass().add("splash-card");
        StackPane splash = new StackPane(content);
        splash.getStyleClass().add("splash-root");
        splash.setPadding(new Insets(45));
        root.setTop(null);
        root.setBottom(null);
        root.setCenter(splash);
    }

    private void buildOriginalChart() {
        RecreatedChart.draw(chart, index -> {
            showEvent(EventCatalog.EVENTS.get(index));
        });
        RecreatedChart.drawTimelineEventCards(chart, index -> showEvent(EventCatalog.EVENTS.get(index)));
    }

    private void showEvent(HistoricalEvent event) {
        stopAnimation();
        if (event.title().equals("Newton's Principia") || event.title().equals("Newton’s laws of motion")) {
            newtonView = new NewtonLawsView(event.title(), event.date(), event.description(), this::showChart);
            root.setTop(historyActionToolbar(event));
            root.setBottom(null);
            root.setCenter(newtonView);
            return;
        }

        if (event.title().equals("Watt condenser patent")) {
            wattView = new WattCondenserView(event.title(), event.date(), event.description(), this::showChart);
            root.setTop(historyActionToolbar(event));
            root.setBottom(null);
            root.setCenter(wattView);
            return;
        }
        String modernId = BatchCatalog.id(event);
        if (!modernId.isBlank()) {
            modernView = new ModernBatchView(modernId, event.title(), event.date(), event.description(), this::showChart);
            root.setTop(historyActionToolbar(event));
            root.setBottom(null);
            root.setCenter(modernView);
            return;
        }
        boolean storyEvent = event.storyId() != null;
        boolean campScene = !storyEvent && event.title().equals("Stone Age life");
        boolean farmingScene = !storyEvent && event.title().equals("Early farming in the Levant");
        String cloudSceneId = CloudEraCatalog.sceneId(event);
        boolean animatedScene = !storyEvent && (campScene || farmingScene || !cloudSceneId.isBlank());

        Button description = new Button("Description");
        description.setId("description-button");
        description.setTooltip(new Tooltip("Read the description aloud. Click again to stop."));
        description.setAccessibleHelp("Read the description aloud. Click again to stop.");
        Slider volume = new Slider(0, 1, .65);
        volume.setPrefWidth(95);
        volume.setTooltip(new Tooltip("Scene sound volume"));
        Label heading = new Label(event.title());
        heading.setMaxWidth(230);
        ToolBar sceneToolbar = new ToolBar(
                button("← Back to chart", this::showChart),
                heading,
                description,
                new Label("Volume"),
                volume
        );

        root.setTop(new VBox(
                sceneToolbar,
                historyActionToolbar(event)
        ));


        // Historical information panel
        Label historyTitle = new Label(event.title());
        historyTitle.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #4e3329;");
        historyTitle.setWrapText(true);

        Label historyDate = new Label(event.date());
        historyDate.setStyle("-fx-font-size: 16px; -fx-text-fill: #806347;");

        Separator separator = new Separator();

        Label overviewTitle = new Label("Historical Overview");
        overviewTitle.setStyle("-fx-font-size: 19px; -fx-font-weight: bold; -fx-text-fill: #4e3329;");

        Label historyDescription = new Label(event.description());
        historyDescription.setWrapText(true);
        historyDescription.setStyle("-fx-font-size: 16px; -fx-text-fill: #4e3329;");
        historyDescription.setMaxWidth(Double.MAX_VALUE);

        VBox historyContent = new VBox(18, historyTitle, historyDate, separator, overviewTitle);
        if (storyEvent) {
            historyContent.getChildren().addAll(
                    note("By " + (event.storyAuthor() == null ? "Community member" : event.storyAuthor())),
                    note("Visibility: " + ("GLOBAL".equalsIgnoreCase(event.storyScope()) ? "Global" : "Personal")));
            if (event.storyTags() != null && !event.storyTags().isBlank())
                historyContent.getChildren().add(note("Tags: " + event.storyTags()));
            if (event.placeName() != null && !event.placeName().isBlank())
                historyContent.getChildren().add(note("Place: " + event.placeName() + coordinateText(event)));
        }
        historyContent.getChildren().addAll(historyDescription, new Separator());
        if (!event.source().isBlank()) {
            Hyperlink sourceLink = new Hyperlink("View Historical Source");
            sourceLink.setWrapText(true);
            sourceLink.setOnAction(e -> getHostServices().showDocument(event.source()));
            historyContent.getChildren().add(sourceLink);
        }

        historyContent.setPadding(new Insets(25));
        historyContent.setStyle("-fx-background-color: #f4ead3;");

        ScrollPane historyScroll = new ScrollPane(historyContent);
        historyScroll.setFitToWidth(true);
        historyScroll.setStyle("-fx-background-color: #f4ead3;");

        StackPane reading = new StackPane(historyScroll);
        reading.setId("reserved-history-panel");
        reading.setMinWidth(220);


        StackPane picture;
        if (storyEvent) {
            ImageView art = new ImageView();
            art.setPreserveRatio(true);
            StackPane storyPicture = new StackPane(art);
            art.fitWidthProperty().bind(storyPicture.widthProperty().subtract(40));
            art.fitHeightProperty().bind(storyPicture.heightProperty().subtract(40));
            storyPicture.setStyle("-fx-background-color: #efdfbb;");
            if (event.hasImage()) {
                Session.async(() -> Session.storyImage(event.storyId()),
                        bytes -> art.setImage(new Image(new java.io.ByteArrayInputStream(bytes))),
                        error -> art.setAccessibleText("Historical picture unavailable: " + error));
            } else {
                Label placeholder = new Label(event.title() + "\n" + event.date());
                placeholder.setWrapText(true);
                placeholder.setStyle("-fx-font-size: 22px; -fx-text-fill: #4e3329;");
                storyPicture.getChildren().add(placeholder);
            }
            picture = storyPicture;
        } else if (campScene) {
            LivingCamp camp = new LivingCamp();
            picture = camp;
            storyAnimation = camp.animation();
        } else if (!cloudSceneId.isBlank()) {
            CloudEraScene scene = new CloudEraScene(cloudSceneId);
            picture = scene;
            storyAnimation = scene.animation();
        } else if (farmingScene) {
            LivingFarming farming = new LivingFarming();
            picture = farming;
            storyAnimation = farming.animation();
        } else {
            if (event.illustrationSheet().isBlank()) {
                Label name = new Label(event.title());
                name.getStyleClass().add("story-title");
                name.setWrapText(true);
                VBox inscription = new VBox(28, name, note(event.date()));
                inscription.setPadding(new Insets(48));
                picture = new StackPane(inscription);
            } else if (!event.illustrationSheet().toLowerCase(java.util.Locale.ROOT).endsWith(".png")) {
                ImageView art = new ImageView(asset(event.illustrationSheet()));
                art.setPreserveRatio(true);
                picture = new StackPane(art);
                art.fitWidthProperty().bind(picture.widthProperty().subtract(40));
                art.fitHeightProperty().bind(picture.heightProperty().subtract(40));
            } else {
                Image atlas = asset(event.illustrationSheet());
                int index = event.illustrationCell() >= 0 ? event.illustrationCell() : EventCatalog.EVENTS.indexOf(event);
                int columns = event.illustrationSheet().equals("prehistory-vignettes.png") ? 3 : 4;
                int rows = event.illustrationSheet().equals("prehistory-vignettes.png") ? 2 : 3;
                ImageView art = new ImageView(atlas);
                double w = atlas.getWidth() / columns, h = atlas.getHeight() / rows;
                art.setViewport(new Rectangle2D((index % columns) * w, (index / columns) * h, w, h));
                art.setPreserveRatio(true);
                picture = new StackPane(art);
                art.fitWidthProperty().bind(picture.widthProperty().subtract(40));
                art.fitHeightProperty().bind(picture.heightProperty().subtract(40));
            }
            picture.getStyleClass().add("original-chart");
        }
        // Animated stories have one animation view; still stories retain a scene view.
        Tab sceneTab = new Tab(storyEvent ? "Story picture" : animatedScene ? "Animation" : "Scene", picture);
        sceneTab.setClosable(false);
        ScrollPane mapView = new ScrollPane();
        mapView.setFitToWidth(true);
        Tab mapTab = new Tab(storyEvent ? "Story map" : "Era map", mapView);
        mapTab.setClosable(false);
        mapTab.setOnSelectionChanged(e -> {
            if (mapTab.isSelected() && mapView.getContent() == null)
                mapView.setContent(storyEvent ? storyMap(event)
                        : EraMap.create(event, url -> getHostServices().showDocument(url)));
        });
        TabPane visuals = new TabPane(sceneTab, mapTab);

        // Routine playback status is not shown in the scene. Keep errors available
        // in the audio controls' tooltips without adding an extra status strip.
        java.util.function.Consumer<String> report = message -> {
            if (message.contains("unavailable") || message.contains("could not")
                    || message.contains("uses Windows speech") || message.contains("unexpectedly")) {
                description.setTooltip(new Tooltip(message));
                volume.setTooltip(new Tooltip(message));
            }
        };
        ScenePlayback current = new ScenePlayback(event, storyAnimation, report);
        playback = current;
        description.setOnAction(e -> {
            boolean enabled = !current.isNarrationEnabled();
            current.setNarrationEnabled(enabled);
            description.pseudoClassStateChanged(
                    javafx.css.PseudoClass.getPseudoClass("narrating"), enabled);
            description.setAccessibleHelp(enabled
                    ? "Stop reading the description." : "Read the description aloud.");
            description.setTooltip(new Tooltip(enabled
                    ? "Stop reading the description." : "Read the description aloud."));
        });
        volume.valueProperty().addListener((o, a, value) -> current.setVolume(value.doubleValue()));
        visuals.getSelectionModel().selectedItemProperty().addListener((o, oldTab, selected) -> {
            boolean showingScene = selected == sceneTab;
            description.setDisable(false);
            current.setActive(showingScene);
        });
        SplitPane split = new SplitPane(visuals, reading);
        split.setDividerPositions(.58);
        root.setCenter(split);
        root.setBottom(null);
        current.setActive(true);
    }

    private javafx.scene.Node storyMap(HistoricalEvent event) {
        if (event.latitude() == null || event.longitude() == null) {
            Label missing = note("This story does not have a map location.");
            missing.setPadding(new Insets(24));
            return new StackPane(missing);
        }
        Session.Story story = new Session.Story(event.storyId(), event.storyAuthor(), event.storyAuthor(),
                event.title(), event.description(), event.storyTags(), event.date(), event.placeName(),
                event.latitude(), event.longitude(), event.hasImage(), event.storyScope(), null, null);
        return new StoryMapView(java.util.List.of(story), ignored -> { });
    }

    private static String coordinateText(HistoricalEvent event) {
        return event.latitude() == null || event.longitude() == null ? ""
                : " (" + event.latitude() + ", " + event.longitude() + ")";
    }

    /** Actions shared by every historical event detail page. */
    private ToolBar historyActionToolbar(HistoricalEvent event) {

        Label status = new Label();
        status.setWrapText(true);
        status.getStyleClass().add("form-hint");

        Button save = HistoryActions.saveButton(
                event.title(),
                event.year(),
                status
        );

        Button print = eventPrintButton(event, status);

        return new ToolBar(save, print, status);
    }

    private Button eventPrintButton(HistoricalEvent event, Label status) {

        Button print = new Button("Print");
        print.setOnAction(action -> {

            String printableText = event.description();

            if (event.source() != null && !event.source().isBlank()) {
                printableText += "\n\nSource: " + event.source();
            }

            HistoryPrintSupport.print(
                    root.getScene() == null ? null : root.getScene().getWindow(),
                    event.title(),
                    event.date(),
                    printableText,
                    status::setText
            );
        });

        return print;
    }

    private void showEventLibrary() {
        stopAnimation();
        TextField search = new TextField();
        search.setPromptText("Search rulers, inventions, events or civilizations");
        VBox entries = new VBox(10);
        entries.setPadding(new Insets(20));
        Runnable update = () -> {
            entries.getChildren().clear();
            String query = search.getText().toLowerCase(java.util.Locale.ROOT).trim();
            EventCatalog.EVENTS.stream().filter(e -> (e.title() + " " + e.date() + " " + e.description()
                            + " " + e.storyTags() + " " + e.storyAuthor() + " " + e.placeName())
                            .toLowerCase(java.util.Locale.ROOT).contains(query))
                    .sorted(java.util.Comparator.comparingInt(HistoricalEvent::year)).forEach(event -> {
                        Button entry = button(event.title() + " • " + event.date(), () -> showEvent(event));
                        entry.setWrapText(true);
                        entry.setMaxWidth(Double.MAX_VALUE);
                        entries.getChildren().add(entry);
                    });
            if (entries.getChildren().isEmpty()) entries.getChildren().add(note("No matching history entries."));
        };
        search.textProperty().addListener((o, a, b) -> update.run());
        update.run();
        ScrollPane list = new ScrollPane(entries);
        list.setFitToWidth(true);
        root.setTop(new VBox(new ToolBar(button("← Back to chart", this::showChart), new Label("Historical events")), search));
        root.setCenter(list);
        root.setBottom(null);
    }


    /** Main-menu entries for the desktop features. */
    private void registerFeatures() {
        navigator.addFeature(new Navigator.Feature("timeline", "Explore the timeline",
                "Browse the illustrated chart of world history and open animated scenes.",
                Role.GUEST, this::showChart));
        navigator.addScreen("stories", "Shared stories",
                "Read, search and share stories with tags and timestamps.",
                Role.USER, StoryView::new);
        navigator.addScreen("saved", "Saved history & reports",
                "Bookmarks, saved selections, and reports you can preview and export.",
                Role.USER, SavedHistoryView::new);
        navigator.addScreen("account", "My account",
                "Change your display name or password.",
                Role.USER, MyAccountView::new);
        navigator.addScreen("admin", "Manage accounts",
                "See everyone who has an account and choose who is an administrator.",
                Role.ADMIN, ManageAccountsView::new);
    }

    private Button button(String text, Runnable action) {
        Button b = new Button(text);
        b.setOnAction(e -> action.run());
        return b;
    }

    private void showChart() {
        stopAnimation();
        if (timelineToolbar == null) {
            timelineToolbar = TimelineSearch.toolbar(chartScroll, chart, this::showEvent, this::showEventLibrary);
            Button menu = button("← Main menu", navigator::mainMenu);
            menu.setId("main-menu-button");
            timelineToolbar.getChildren().add(0, menu);
            timelineToolbar.getChildren().add(Theme.toggleButton());
        }
        root.setTop(timelineToolbar);
        root.setBottom(null);
        root.setCenter(chartScroll);
        refreshTimelineStories();
        fitChartHeight();
        javafx.application.Platform.runLater(this::fitChartHeight);
    }

    private void refreshTimelineStories() {
        Session.async(Session::listStories, stories -> {
            EventCatalog.syncStories(stories);
            RecreatedChart.drawTimelineEventCards(chart, index -> showEvent(EventCatalog.EVENTS.get(index)));
            if (root.getCenter() == chartScroll) fitChartHeight();
        }, error -> {
            Alert warning = new Alert(Alert.AlertType.WARNING);
            warning.setTitle("Timeline stories unavailable");
            warning.setHeaderText("Could not load your stories into timeline search.");
            warning.setContentText(error);
            warning.show();
        });
    }

    /**
     * Fit the full chart and its year ruler, retaining horizontal navigation.
     */
    private void fitChartHeight() {
        double height = chartScroll.getViewportBounds().getHeight();
        if (height <= 0) return;
        zoom = Math.max(.01, (height - 4) / chart.getPrefHeight());
        // Origin-based scaling avoids displaced bounds when the window shrinks.
        chart.getTransforms().setAll(new javafx.scene.transform.Scale(zoom, zoom, 0, 0));
        chartScroll.setVvalue(0);
    }

    private Label note(String text) {
        Label l = new Label(text);
        l.setWrapText(true);
        l.setPadding(new Insets(12));
        return l;
    }

    private void stopAnimation() {
        if (modernView != null) {
            modernView.close();
            modernView = null;
        }
        if (wattView != null) {
            wattView.close();
            wattView = null;
        }
        if (newtonView != null) {
            newtonView.close();
            newtonView = null;
        }
        if (storyAnimation != null) {
            storyAnimation.stop();
            storyAnimation = null;
        }
        if (playback != null) {
            playback.close();
            playback = null;
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
