package application;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class Main extends Application {
    private static final double AUTH_WIDTH = 1120;
    private static final double AUTH_HEIGHT = 645;
    private static final double MAIN_WIDTH = 1440;
    private static final double MAIN_HEIGHT = 800;
    private static final double MAIN_MIN_WIDTH = 1280;
    private static final double MAIN_MIN_HEIGHT = 720;

    private static Stage primaryStage;

    @Override
    public void start(Stage stage) {
        primaryStage = stage;
        primaryStage.setTitle("BlueMoon — Hệ thống Quản lý & Thu phí Chung cư");
        showLoginView();
        primaryStage.show();
    }

    public static void showLoginView() {
        Parent root = loadRoot("/views/auth/LoginView.fxml");
        setAuthScene(root);
    }

    public static void showRegisterView() {
        Parent root = loadRoot("/views/auth/RegisterView.fxml");
        setAuthScene(root);
    }

    public static void showMainLayout() {
        Parent root = loadRoot("/views/MainLayout.fxml");
        Scene scene = new Scene(root, MAIN_WIDTH, MAIN_HEIGHT);
        primaryStage.setMinWidth(MAIN_MIN_WIDTH);
        primaryStage.setMinHeight(MAIN_MIN_HEIGHT);
        primaryStage.setResizable(true);
        primaryStage.setScene(scene);
        primaryStage.setMaximized(true);
    }

    private static void setAuthScene(Parent root) {
        Scene scene = new Scene(root, AUTH_WIDTH, AUTH_HEIGHT);
        primaryStage.setMaximized(false);
        primaryStage.setMinWidth(AUTH_WIDTH);
        primaryStage.setMinHeight(AUTH_HEIGHT);
        primaryStage.setResizable(true);
        primaryStage.setScene(scene);
        primaryStage.sizeToScene();
        primaryStage.centerOnScreen();
    }

    private static Parent loadRoot(String resourcePath) {
        URL url = Main.class.getResource(resourcePath);
        if (url == null) {
            throw new IllegalStateException("Không tìm thấy tệp FXML: " + resourcePath);
        }
        try {
            return new FXMLLoader(url).load();
        } catch (IOException e) {
            throw new RuntimeException("Lỗi nạp tệp FXML " + resourcePath + ": " + e.getMessage(), e);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}