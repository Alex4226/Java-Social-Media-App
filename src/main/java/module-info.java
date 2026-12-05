module socialnetwork {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires org.postgresql.jdbc;

    opens controller to javafx.fxml;
    opens domain to javafx.base;
    opens app to javafx.fxml;
    exports app;
}