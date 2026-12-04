package ui;

import service.ParkingServiceImpl;
import service.ParkingService;

import javax.swing.*;

public class MainFrame extends JFrame {
    private final ParkingService service; // 화면이 아는 유일한 백엔드 창구

    public MainFrame(ParkingService service) {
        this.service = service;

        setTitle("주차장 관리 시스템");
        setSize(1000, 700);
        setLocationRelativeTo(null);                // 화면 가운데에 띄우기
        setDefaultCloseOperation(EXIT_ON_CLOSE);    // x 누르면 프로그램 종료

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("입출차", new EntryPanel(service));

        MapPanel mapPanel = new MapPanel(service);
        tabs.addTab("현황 맵", mapPanel);

        PassPanel passPanel = new PassPanel(service);
        tabs.addTab("정기권", passPanel);

        RecordPanel recordPanel = new RecordPanel(service);
        tabs.addTab("기록 조회", recordPanel);

        StatsPanel statsPanel = new StatsPanel(service);
        tabs.addTab("통계", statsPanel);

        tabs.addChangeListener(e -> {
            if(tabs.getSelectedComponent() == mapPanel) mapPanel.refresh();
            if(tabs.getSelectedComponent() == passPanel) passPanel.refresh();
            if(tabs.getSelectedComponent() == recordPanel) recordPanel.refresh();
            if(tabs.getSelectedComponent() == statsPanel) statsPanel.refresh();
        });

        add(tabs);
    }

    public static void main(String[] args) {
        ParkingService service = new ParkingServiceImpl();

        SwingUtilities.invokeLater(() -> new MainFrame(service).setVisible(true));
    }
}
