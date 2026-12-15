package application;

import javafx.application.Application;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

public class Main extends Application {
    @Override
    public void start(Stage primaryStage) {
        BorderPane root = new BorderPane();
        Label statusLabel = new Label("BlueMoon Management System v1.0 – Core Scaffolding Ready");
        statusLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #1B4965;");
        root.setCenter(statusLabel);
        BorderPane.setAlignment(statusLabel, Pos.CENTER);

        Scene scene = new Scene(root, 1280, 720);
        if (getClass().getResource("application.css") != null) {
            scene.getStylesheets().add(getClass().getResource("application.css").toExternalForm());
        }

        primaryStage.setTitle("Quản lý & Thu phí Chung cư BlueMoon (v1.0)");
        primaryStage.setMinWidth(1280);
        primaryStage.setMinHeight(720);
        primaryStage.setScene(scene);
        primaryStage.setMaximized(true);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}