package org.example.historyinaglimpse;

import javafx.geometry.Insets;
import javafx.geometry.Rectangle2D;
import javafx.geometry.VPos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Line;
import javafx.scene.shape.SVGPath;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/** One shared, ordered drawing specification keeps the desktop chart and preview identical. */
final class RecreatedChart {
    static void draw(Pane pane, IntConsumer openStory) {
        pane.getChildren().clear();
        try (var size = RecreatedChart.class.getResourceAsStream("/chart-size.tsv")) {
            if (size == null) throw new IOException("Missing chart dimensions");
            var reader = new BufferedReader(new InputStreamReader(size, StandardCharsets.UTF_8));
            String[] dimensions = reader.readLine().split("\t");
            pane.setPrefSize(n(dimensions[0]), n(dimensions[1]));
        } catch (IOException ex) { throw new IllegalStateException("Cannot load chart dimensions", ex); }
        Map<String, Image> images = new HashMap<>();
        try (var source = RecreatedChart.class.getResourceAsStream("/chart-layout.tsv")) {
            if (source == null) throw new IOException("Missing chart layout");
            var reader = new BufferedReader(new InputStreamReader(source, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] f = line.split("\t", -1);
                Node node;
                switch (f[0]) {
                    case "RECT" -> {
                        Rectangle r = new Rectangle(n(f[1]), n(f[2]), n(f[3]), n(f[4]));
                        r.setFill(paint(f[5])); r.setStroke(paint(f[6])); r.setStrokeWidth(n(f[7])); node = r;
                        if (Math.abs(n(f[1]) - 1020) < 1 && Math.abs(n(f[2]) - 1048) < 1)
                            r.setUserData("timeline-ruler-background");
                    }
                    case "PATH" -> {
                        SVGPath p = new SVGPath(); p.setContent(f[4]); p.setFill(paint(f[1]));
                        p.setStroke(paint(f[2])); p.setStrokeWidth(n(f[3])); node = p;
                        if (f[4].matches("M\\s+[-\\d.]+\\s+130(?:\\.0)?\\s+L\\s+[-\\d.]+\\s+1048(?:\\.0)?")) {
                            p.setUserData("timeline-gridline");
                            p.getProperties().put("timeline-original-path", f[4]);
                        } else if (f[4].matches("M\\s+[-\\d.]+\\s+1048(?:\\.0)?\\s+L\\s+[-\\d.]+\\s+1060(?:\\.0)?"))
                            p.setUserData("timeline-ruler-tick");
                        if (f.length > 5) {
                            int index = Integer.parseInt(f[5]);
                            p.setCursor(Cursor.HAND);
                            Tooltip.install(p, new Tooltip("Open " + EventCatalog.EVENTS.get(index).title()));
                            p.setOnMouseClicked(e -> openStory.accept(index));
                            p.setOnMouseEntered(e -> p.setStrokeWidth(3));
                            p.setOnMouseExited(e -> p.setStrokeWidth(n(f[3])));
                        } else if (f[1].equals("none")) p.setMouseTransparent(true);
                    }
                    case "TEXT" -> {
                        Text t = new Text(f[6]); t.setX(n(f[1])); t.setY(n(f[2]));
                        t.setTextOrigin(VPos.TOP); t.setFill(paint(f[5]));
                        t.setFont(Font.font("Times New Roman", f[4].equals("bold") ? FontWeight.BOLD : FontWeight.NORMAL, n(f[3])));
                        if (Math.abs(n(f[2]) - 1069) < 1 && f[6].matches("\\d{1,4}"))
                            t.setUserData("timeline-year-label");
                        node = t;
                    }
                    case "IMAGE" -> {
                        Image image = images.computeIfAbsent(f[1], name -> {
                            var url = RecreatedChart.class.getResource("/images/" + name);
                            if (url == null) throw new IllegalStateException("Missing chart image: " + name);
                            Image loaded = new Image(url.toExternalForm());
                            if (loaded.isError()) throw new IllegalStateException("Cannot load chart image: " + name);
                            return loaded;
                        });
                        ImageView v = new ImageView(image);
                        v.setX(n(f[2])); v.setY(n(f[3])); v.setFitWidth(n(f[4])); v.setFitHeight(n(f[5]));
                        if (f.length == 10) {
                            double w = image.getWidth() / n(f[8]), h = image.getHeight() / n(f[9]);
                            v.setViewport(new Rectangle2D(n(f[6]) * w, n(f[7]) * h, w, h));
                        }
                        node = v;
                    }
                    case "HOTSPOT" -> {
                        int index = Integer.parseInt(f[1]);
                        Rectangle r = new Rectangle(n(f[2]), n(f[3]), n(f[4]), n(f[5]));
                        String cloudId = CloudEraCatalog.sceneId(EventCatalog.EVENTS.get(index));
                        if (!cloudId.isBlank() && n(f[4]) == 130 && n(f[5]) == 92) {
                            CloudEraThumbnail thumbnail = new CloudEraThumbnail(cloudId);
                            thumbnail.resizeRelocate(n(f[2]), n(f[3]), n(f[4]), n(f[5]));
                            pane.getChildren().add(thumbnail);
                        }
                        String batchId=BatchCatalog.id(EventCatalog.EVENTS.get(index));
                        if(!batchId.isBlank()){var thumb=ModernBatchView.thumbnail(batchId);thumb.resizeRelocate(n(f[2]),n(f[3]),130,92);thumb.setClip(new Rectangle(130,92));pane.getChildren().add(thumb);}
                        // Science entries share the era-card preview size and left-hand alignment.
                        String title=EventCatalog.EVENTS.get(index).title();
                        if(n(f[4])==330 && (cloudId.equals("royal-society") || title.equals("Newton's Principia") || title.equals("Watt condenser patent"))) {
                            javafx.scene.layout.StackPane preview;
                            if(cloudId.equals("royal-society")) preview=new CloudEraThumbnail(cloudId);
                            
                            else {
                                if(title.equals("Watt condenser patent")) {
                                    WattCondenserView.Engine engine=new WattCondenserView.Engine(true);
                                    engine.canvas.widthProperty().unbind();engine.canvas.heightProperty().unbind();
                                    engine.canvas.setWidth(1000);engine.canvas.setHeight(650);engine.draw();
                                    ImageView image=new ImageView(engine.canvas.snapshot(null,null));image.setFitWidth(130);image.setFitHeight(92);image.setPreserveRatio(true);
                                    preview=new javafx.scene.layout.StackPane(image);preview.setManaged(false);preview.setMouseTransparent(true);
                                } else {
                                NewtonLawsView.Experiment illustration=new NewtonLawsView.Experiment(2);
                                // The experiment's detached layout initially has zero width. Render
                                // its canvas explicitly before taking a silent, static preview.
                                illustration.canvas.widthProperty().unbind();illustration.canvas.heightProperty().unbind();
                                illustration.canvas.setWidth(1000);illustration.canvas.setHeight(667);illustration.advance(0);
                                ImageView image=new ImageView(illustration.canvas.snapshot(null,null));
                                image.setFitWidth(130);image.setFitHeight(92);image.setPreserveRatio(true);
                                preview=new javafx.scene.layout.StackPane(image);preview.setManaged(false);preview.setMouseTransparent(true);
                            }
                                }

                            preview.setId(cloudId.equals("royal-society")?"royal-society-thumbnail":title.equals("Watt condenser patent")?"watt-condenser-thumbnail":title.equals("Declaration of Independence")?"declaration-thumbnail":"newtons-laws-thumbnail");
                            preview.resizeRelocate(n(f[2]),n(f[3]),130,92);
                            preview.setStyle("-fx-background-color:#efdfbb;-fx-border-color:#9a8564;-fx-border-width:.7;");
                            preview.setClip(new Rectangle(130,92));pane.getChildren().add(preview);
                        }
                        r.setFill(Color.TRANSPARENT); r.setStroke(Color.TRANSPARENT); r.setCursor(Cursor.HAND);
                        Tooltip.install(r, new Tooltip(f[6]));
                        r.setOnMouseEntered(e -> { r.setStroke(Color.web("#9b482b")); r.setStrokeWidth(2); });
                        r.setOnMouseExited(e -> r.setStroke(Color.TRANSPARENT));
                        r.setOnMouseClicked(e -> openStory.accept(index)); node = r;
                    }
                    case "TIMELINE_EVENT" -> {
                        node = null;
                    }
                    default -> throw new IOException("Unknown chart drawing type: " + f[0]);
                }
                if (node != null) pane.getChildren().add(node);
            }
        } catch (IOException | NumberFormatException ex) {
            throw new IllegalStateException("Cannot read recreated chart", ex);
        }
    }

    static double xForYear(int year) {
        List<double[]> ticks = yearTicks();
        if (ticks.isEmpty()) throw new IllegalStateException("Timeline year ruler has no numeric ticks.");
        if (year <= ticks.get(0)[0]) return ticks.get(0)[1];
        for (int i = 1; i < ticks.size(); i++) {
            double[] previous = ticks.get(i - 1);
            double[] next = ticks.get(i);
            if (year <= next[0]) {
                double fraction = (year - previous[0]) / (next[0] - previous[0]);
                return previous[1] + fraction * (next[1] - previous[1]);
            }
        }
        return ticks.get(ticks.size() - 1)[1];
    }

    static void drawTimelineEventCards(Pane pane, IntConsumer openEvent) {
        pane.getChildren().removeIf(node -> node.getId() != null
                && (node.getId().startsWith("timeline-event-card-")
                || node.getId().startsWith("timeline-event-card-stem-")));
        List<HistoricalEvent> supplemental = new ArrayList<>();
        try (var source = RecreatedChart.class.getResourceAsStream("/chart-layout.tsv")) {
            if (source == null) throw new IOException("Missing chart layout");
            try (var reader = new BufferedReader(new InputStreamReader(source, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] fields = line.split("\t", -1);
                    if (fields.length > 1 && fields[0].equals("TIMELINE_EVENT")) {
                        HistoricalEvent event = EventCatalog.EVENTS.get(Integer.parseInt(fields[1]));
                        if (event.storyId() == null) supplemental.add(event);
                    }
                }
            }
        } catch (IOException | NumberFormatException ex) {
            throw new IllegalStateException("Cannot read supplemental timeline events", ex);
        }
        EventCatalog.EVENTS.stream().filter(event -> event.storyId() != null).forEach(supplemental::add);
        supplemental.sort(Comparator.comparingDouble((HistoricalEvent event) -> xForYear(event.year()))
                .thenComparing(HistoricalEvent::title, String.CASE_INSENSITIVE_ORDER));
        List<List<double[]>> occupiedRows = new ArrayList<>();
        final double cardWidth = 190;
        final double cardHeight = 86;
        final double firstRowY = 1062;
        for (HistoricalEvent event : supplemental) {
            int index = EventCatalog.EVENTS.indexOf(event);
            double x = xForYear(event.year());
            double cardX = Math.max(0, Math.min(pane.getPrefWidth() - cardWidth, x - cardWidth / 2));
            int row = 0;
            while (row < occupiedRows.size()
                    && occupiedRows.get(row).stream().anyMatch(bounds ->
                    cardX < bounds[1] + 14 && cardX + cardWidth + 14 > bounds[0])) row++;
            if (row == occupiedRows.size()) occupiedRows.add(new ArrayList<>());
            occupiedRows.get(row).add(new double[]{cardX, cardX + cardWidth});
            double cardY = firstRowY + row * (cardHeight + 12);
            String cardId = event.storyId() == null
                    ? "timeline-event-card-" + index
                    : "timeline-event-card-story-" + event.storyId();

            StackPane artFrame = new StackPane();
            artFrame.setMinSize(70, 72);
            artFrame.setPrefSize(70, 72);
            artFrame.setStyle("-fx-background-color: #dfcfad;");
            ImageView art = eventThumbnail(event);
            if (art != null) {
                artFrame.getChildren().add(art);
            } else {
                Label placeholder = new Label(event.storyId() == null ? "Historical event" : "Community story");
                placeholder.setWrapText(true);
                placeholder.setStyle("-fx-font-size: 10px; -fx-text-fill: #634b32;");
                artFrame.getChildren().add(placeholder);
            }
            Label title = new Label(event.title());
            title.setWrapText(true);
            title.setMaxWidth(100);
            title.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #302b23;");
            Label date = new Label(event.date());
            date.setWrapText(true);
            date.setMaxWidth(100);
            date.setStyle("-fx-font-size: 11px; -fx-text-fill: #634b32;");
            VBox details = new VBox(5, title, date);
            if (event.storyId() != null && event.storyAuthor() != null && !event.storyAuthor().isBlank()) {
                Label author = new Label("By " + event.storyAuthor());
                author.setWrapText(true);
                author.setMaxWidth(100);
                author.setStyle("-fx-font-size: 10px; -fx-text-fill: #634b32;");
                details.getChildren().add(author);
            }
            HBox contents = new HBox(7, artFrame, details);
            contents.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            contents.setPadding(new Insets(6));
            StackPane card = new StackPane(contents);
            card.setId(cardId);
            card.setManaged(false);
            card.resizeRelocate(cardX, cardY, cardWidth, cardHeight);
            card.setStyle(event.storyId() == null
                    ? "-fx-background-color: #efdfbb; -fx-border-color: #9a8564; -fx-border-width: 1;"
                    : "-fx-background-color: #efdfbb; -fx-border-color: #9b382b; -fx-border-width: 1.5;");
            card.setCursor(Cursor.HAND);
            Tooltip.install(card, new Tooltip(event.title() + " • " + event.date()));
            card.setOnMouseClicked(e -> openEvent.accept(index));
            pane.getChildren().add(card);
        }
        double rulerShift = occupiedRows.isEmpty() ? 0 : occupiedRows.size() * (cardHeight + 12) + 4;
        double previousShift = pane.getProperties().get("timeline-ruler-offset") instanceof Number value
                ? value.doubleValue() : 0;
        moveYearRuler(pane, rulerShift, rulerShift - previousShift);
        pane.getProperties().put("timeline-ruler-offset", rulerShift);
        pane.setPrefSize(pane.getPrefWidth(), 1100 + rulerShift);
    }

    private static void moveYearRuler(Pane pane, double offset, double delta) {
        double newRulerTop = 1048 + offset;
        for (Node node : pane.getChildren()) {
            if ("timeline-ruler-background".equals(node.getUserData())) {
                Rectangle ruler = (Rectangle) node;
                ruler.setY(ruler.getY() + delta);
            } else if ("timeline-year-label".equals(node.getUserData())) {
                javafx.scene.text.Text label = (javafx.scene.text.Text) node;
                label.setY(label.getY() + delta);
            } else if ("timeline-ruler-tick".equals(node.getUserData())) {
                node.setTranslateY(node.getTranslateY() + delta);
            } else if ("timeline-gridline".equals(node.getUserData())) {
                SVGPath gridline = (SVGPath) node;
                String originalPath = (String) gridline.getProperties().get("timeline-original-path");
                gridline.setContent(originalPath.replaceFirst("\\s1048(?:\\.0)?$", " " + newRulerTop));
            }
        }
    }

    private static ImageView eventThumbnail(HistoricalEvent event) {
        if (event.storyId() != null) {
            if (!event.hasImage()) return null;
            ImageView image = new ImageView();
            image.setPreserveRatio(true);
            image.setFitWidth(70);
            image.setFitHeight(72);
            Session.async(() -> Session.storyImage(event.storyId()),
                    bytes -> image.setImage(new Image(new ByteArrayInputStream(bytes))),
                    error -> image.setAccessibleText("Historical picture unavailable: " + error));
            return image;
        }
        if (event.illustrationSheet() == null || event.illustrationSheet().isBlank()) return null;
        var url = RecreatedChart.class.getResource("/images/" + event.illustrationSheet());
        if (url == null) return null;
        Image atlas = new Image(url.toExternalForm());
        if (atlas.isError()) return null;
        if (!event.illustrationSheet().equals("prehistory-vignettes.png")
                && !event.illustrationSheet().equals("historical-vignettes.png")) {
            ImageView image = new ImageView(atlas);
            image.setFitWidth(70);
            image.setFitHeight(72);
            image.setPreserveRatio(true);
            return image;
        }
        int columns = event.illustrationSheet().equals("prehistory-vignettes.png") ? 3 : 4;
        int rows = event.illustrationSheet().equals("prehistory-vignettes.png") ? 2 : 3;
        int cell = event.illustrationCell() >= 0 ? event.illustrationCell() : EventCatalog.EVENTS.indexOf(event);
        if (cell >= columns * rows) return null;
        double cellWidth = atlas.getWidth() / columns;
        double cellHeight = atlas.getHeight() / rows;
        ImageView image = new ImageView(atlas);
        image.setViewport(new Rectangle2D((cell % columns) * cellWidth, (cell / columns) * cellHeight,
                cellWidth, cellHeight));
        image.setFitWidth(76);
        image.setFitHeight(78);
        image.setPreserveRatio(true);
        return image;
    }

    private static List<double[]> yearTicks() {
        List<double[]> raw = new ArrayList<>();
        try (var source = RecreatedChart.class.getResourceAsStream("/chart-layout.tsv")) {
            if (source == null) throw new IOException("Missing chart layout");
            try (var reader = new BufferedReader(new InputStreamReader(source, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] fields = line.split("\t", -1);
                    if (fields.length != 7 || !fields[0].equals("TEXT")
                            || Math.abs(n(fields[2]) - 1069) > 1
                            || !fields[6].matches("\\d{1,4}")) continue;
                    raw.add(new double[]{Double.parseDouble(fields[6]), n(fields[1]) + 22});
                }
            }
        } catch (IOException | NumberFormatException ex) {
            throw new IllegalStateException("Cannot read timeline year ruler", ex);
        }
        raw.sort(java.util.Comparator.comparingDouble(tick -> tick[1]));
        List<double[]> signed = new ArrayList<>();
        double previous = Double.POSITIVE_INFINITY;
        boolean commonEra = false;
        for (double[] tick : raw) {
            if (!commonEra && tick[0] >= previous) commonEra = true;
            signed.add(new double[]{commonEra ? tick[0] : -tick[0], tick[1]});
            previous = tick[0];
        }
        return signed;
    }

    private static double n(String value) { return Double.parseDouble(value); }
    private static Color paint(String value) { return value.equals("none") ? Color.TRANSPARENT : Color.web(value); }
    private RecreatedChart() {}
}
