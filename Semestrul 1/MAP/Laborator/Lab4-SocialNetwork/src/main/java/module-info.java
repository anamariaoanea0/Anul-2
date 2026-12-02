module socialnetwork {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;

    opens app to javafx.graphics, javafx.fxml;
    opens controller to javafx.fxml;
    opens domain to javafx.base;

    exports app;
    exports controller;
    exports domain;
    exports service;
    exports repository;
    exports validator;
    exports factory;
    exports util.paging;
    exports util.observer;
}