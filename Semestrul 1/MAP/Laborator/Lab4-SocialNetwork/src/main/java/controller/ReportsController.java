package controller;

import domain.User;
import dto.*;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import service.RaportService;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Controller responsible for computing and displaying user reports and statistics on demand.
 */
public class ReportsController {
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // R1
    @FXML private DatePicker fromDatePicker;
    @FXML private DatePicker toDatePicker;
    @FXML private TableView<HistoryEvent> historyTable;
    @FXML private TableColumn<HistoryEvent, String> histDateColumn;
    @FXML private TableColumn<HistoryEvent, String> histTypeColumn;
    @FXML private TableColumn<HistoryEvent, String> histUserColumn;
    @FXML private TableColumn<HistoryEvent, String> histStatusColumn;

    // R2
    @FXML private Spinner<Integer> topNSpinner;
    @FXML private TableView<UserStat> topUsersTable;
    @FXML private TableColumn<UserStat, Long> topUserIdColumn;
    @FXML private TableColumn<UserStat, String> topUserNameColumn;
    @FXML private TableColumn<UserStat, Long> topFriendsCountColumn;

    // R3
    @FXML private TableView<FriendSuggestion> suggestionsTable;
    @FXML private TableColumn<FriendSuggestion, Long> suggestionsUserIdColumn;
    @FXML private TableColumn<FriendSuggestion, String> suggestionsUserNameColumn;
    @FXML private TableColumn<FriendSuggestion, Long> suggestionsMutualColumn;

    
    // R4
    @FXML private PieChart requestsPieChart;
    @FXML private BarChart<String, Number> friendshipsBarChart;

    private RaportService raportService;
    private User activeUser;

    /**
     * Initializes table columns, cell value factories, and default spinner/date values.
     */
    @FXML
    public void initialize() {
        histDateColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().date().format(DATE_FORMATTER)));
        histTypeColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().type()));
        histUserColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().otherUser()));
        histStatusColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().status()));

        topUserIdColumn.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().user().getId()));
        topUserNameColumn.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().user().getFirstName() + " " + c.getValue().user().getLastName()));
        topFriendsCountColumn.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().nrPrieteni()));

        suggestionsUserIdColumn.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().user().getId()));
        suggestionsUserNameColumn.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().user().getFirstName() + " " + c.getValue().user().getLastName()));
        suggestionsMutualColumn.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().mutualFriends()));

        topNSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 50, 5));
        fromDatePicker.setValue(LocalDate.now().minusMonths(1));
        toDatePicker.setValue(LocalDate.now());
    }

    /**
     * Injects the RaportService dependency.
     *
     * @param raportService the RaportService instance
     */
    public void setService(RaportService raportService) {
        this.raportService = raportService;
    }

    /**
     * Sets the active user for whom reports are generated and clears previous report outputs.
     *
     * @param user the active User, or null if none is selected
     */
    public void setActiveUser(User user) {
        this.activeUser = user;
        clearAllViews();
    }

    private void clearAllViews() {
        historyTable.getItems().clear();
        topUsersTable.getItems().clear();
        suggestionsTable.getItems().clear();
        requestsPieChart.getData().clear();
        friendshipsBarChart.getData().clear();
    }

    /**
     * R1: Validates the selected date range and populates the chronological activity history table.
     */
    @FXML
    private void handleGenerateHistory() {
        if (activeUser == null) return;
        LocalDate from = fromDatePicker.getValue();
        LocalDate to = toDatePicker.getValue();

        if (from == null || to == null) {
            MessageAlert.error(fromDatePicker, "Invalid Period", "Please select both start and end dates!");
            return;
        }
        if (from.isAfter(to)) {
            MessageAlert.error(fromDatePicker, "Invalid Period", "Start date cannot be after end date!");
            return;
        }

        try {
            List<HistoryEvent> history = raportService.getHistoryBetween(
                    activeUser.getId(), from.atStartOfDay(), to.atTime(LocalTime.MAX));
            historyTable.setItems(FXCollections.observableList(history));
            if (history.isEmpty()) {
                MessageAlert.info(historyTable, "Empty Report", "No friendships or requests found in the selected period.");
            }
        } catch (RuntimeException e) {
            MessageAlert.error(historyTable, "Report Error", e.getMessage());
        }
    }

    /**
     * R2: Generates the Top N users ranked by friend count.
     */
    @FXML
    private void handleGenerateTopN() {
        Integer n = topNSpinner.getValue();
        if (n == null || n <= 0) {
            MessageAlert.error(topNSpinner, "Invalid Value", "N must be a positive integer!");
            return;
        }

        try {
            List<UserStat> topUsers = raportService.getTopUsers(n);
            topUsersTable.setItems(FXCollections.observableList(topUsers));
            if (topUsers.isEmpty()) {
                MessageAlert.info(topUsersTable, "Empty Report", "No users found in the network.");
            }
        } catch (RuntimeException e) {
            MessageAlert.error(topUsersTable, "Report Error", e.getMessage());
        }
    }

    /**
     * R3: Generates friend suggestions ordered descending by mutual friends count.
     */
    @FXML
    private void handleGenerateSuggestions() {
        if (activeUser == null) return;
        try {
            List<FriendSuggestion> suggestions = raportService.getFriendSuggestions(activeUser.getId());
            suggestionsTable.setItems(FXCollections.observableList(suggestions));
            if (suggestions.isEmpty()) {
                MessageAlert.info(suggestionsTable, "Empty Report", "No friend suggestions available for this user.");
            }
        } catch (RuntimeException e) {
            MessageAlert.error(suggestionsTable, "Report Error", e.getMessage());
        }
    }

    /**
     * R4: Populates the PieChart (requests by status) and BarChart (new friendships per month).
     */
    @FXML
    private void handleGenerateStatistics() {
        if (activeUser == null) return;
        try {
            List<RequestStatusStat> statusStats = raportService.getRequestsByStatus(activeUser.getId());
            List<MonthStat> monthStats = raportService.getFriendshipsPerMonth(activeUser.getId());

            requestsPieChart.getData().setAll(statusStats.stream()
                    .map(s -> new PieChart.Data(s.status().name() + " (" + s.count() + ")", s.count()))
                    .toList());

            XYChart.Series<String, Number> series = new XYChart.Series<>();
            series.setName("New Friendships");
            monthStats.forEach(m -> series.getData().add(new XYChart.Data<>(m.month().toString(), m.count())));
            friendshipsBarChart.getData().setAll(List.of(series));

            if (statusStats.isEmpty() && monthStats.isEmpty()) {
                MessageAlert.info(requestsPieChart, "Empty Report", "No statistics available for this user.");
            }
        } catch (RuntimeException e) {
            MessageAlert.error(requestsPieChart, "Report Error", e.getMessage());
        }
    }
}