package ui;

import dto.SpotStatus;
import exception.ParkingException;
import model.SpotType;
import model.VehicleType;
import service.ParkingService;

import javax.swing.*;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

public class MapPanel extends JPanel {

    private final ParkingService service;

    private static final char[] ZONES = {'A', 'B', 'C', 'D'};
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MM/dd HH:mm");

    // SRS 11장 현황 맵 색상: [빈 자리, 점유]
    private static final Map<SpotType, Color[]> COLORS = Map.of(
            SpotType.GENERAL, new Color[]{Color.WHITE, new Color(0xB0B0B0)},
            SpotType.LARGE,   new Color[]{new Color(0xFFF6CC), new Color(0xF5A65B)},
            SpotType.COMPACT, new Color[]{new Color(0xE3F5D8), new Color(0x7CC47F)},
            SpotType.EV,      new Color[]{new Color(0xDDF0FF), new Color(0x6FA8DC)});

    private final JLabel emptyCountLabel = new JLabel();
    private final JPanel floorButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    private final JPanel gridPanel = new JPanel(new GridLayout(ZONES.length, 1, 0, 8));
    private final JLabel infoLabel = new JLabel("주차면을 클릭하면 상세 정보가 표시됩니다.");

    private String currentFloor;

    public MapPanel(ParkingService service) {
        this.service = service;

        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        // 위: 빈자리 수 + 층 버튼
        JPanel top = new JPanel(new GridLayout(2, 1, 0, 6));
        top.add(emptyCountLabel);
        top.add(floorButtons);
        add(top, BorderLayout.NORTH);

        // 가운데: 구역별 격자
        add(gridPanel, BorderLayout.CENTER);

        // 아래: 선택 정보 + 범례
        JPanel bottom = new JPanel(new GridLayout(2, 1, 0, 6));
        bottom.add(infoLabel);
        bottom.add(createLegend());
        add(bottom, BorderLayout.SOUTH);

        createFloorButtons();
        refresh();
    }

    /** 입출차 후나 탭을 열 때 호출: 서비스에서 최신 상태를 다시 읽어 그린다 */
    public void refresh() {
        updateEmptyCounts();
        drawFloor(currentFloor);
    }

    // ── 층 버튼 ─────────────────────────────────────
    private void createFloorButtons() {
        List<String> floors = service.getFloors();
        currentFloor = floors.contains("1F") ? "1F" : floors.get(0);

        ButtonGroup group = new ButtonGroup();         // 하나만 눌린 상태 유지
        for (String floor : floors) {
            JToggleButton b = new JToggleButton(floor);
            b.setSelected(floor.equals(currentFloor));
            b.addActionListener(e -> {
                currentFloor = floor;
                drawFloor(floor);
            });
            group.add(b);
            floorButtons.add(b);
        }
    }

    // ── 빈자리 수 ───────────────────────────────────
    private void updateEmptyCounts() {
        Map<SpotType, Integer> c = service.getEmptyCounts();
        emptyCountLabel.setText(String.format("빈자리  일반 %d · 대형 %d · 경차 %d · 전기차 %d",
                c.getOrDefault(SpotType.GENERAL, 0), c.getOrDefault(SpotType.LARGE, 0),
                c.getOrDefault(SpotType.COMPACT, 0), c.getOrDefault(SpotType.EV, 0)));
    }

    // ── 격자 그리기 ─────────────────────────────────
    private void drawFloor(String floor) {
        gridPanel.removeAll();
        List<SpotStatus> spots = service.getFloorStatus(floor);

        for (char zone : ZONES) {
            JPanel row = new JPanel(new GridLayout(1, 0, 6, 0));   // 칸 수만큼 가로로
            row.setBorder(BorderFactory.createTitledBorder(zone + "구역"));
            for (SpotStatus s : spots) {
                if (s.zone() == zone) row.add(createSpotButton(s));
            }
            gridPanel.add(row);
        }
        gridPanel.revalidate();   // 부품이 바뀌었으니 배치 다시 계산
        gridPanel.repaint();      // 화면 다시 그리기
    }

    private JButton createSpotButton(SpotStatus s) {
        String text = s.occupied()
                ? String.format("<html><center>%02d<br><b>%s</b></center></html>", s.number(), s.plate())
                : String.format("<html><center>%02d<br>%s</center></html>", s.number(), spotTypeName(s.type()));
        JButton b = new JButton(text);

        Color[] c = COLORS.get(s.type());
        b.setBackground(s.occupied() ? c[1] : c[0]);
        b.setContentAreaFilled(false);   // 기본 버튼 무늬 끄기
        b.setOpaque(true);               // 배경색이 보이게
        b.setFocusPainted(false);

        b.addActionListener(e -> showSpotInfo(s));
        return b;
    }

    // ── 칸 클릭 ─────────────────────────────────────
    private void showSpotInfo(SpotStatus s) {
        if (!s.occupied()) {
            infoLabel.setText(s.spotCode() + " · 빈 자리 (" + spotTypeName(s.type()) + ")");
            return;
        }
        try {
            int fee = service.estimateFee(s.plate());
            infoLabel.setText(String.format("%s · %s (%s) · 입차 %s · 현재 예상 요금 %,d원",
                    s.spotCode(), s.plate(), vehicleTypeName(s.vehicleType()),
                    s.entryTime().format(TIME), fee));
        } catch (ParkingException e) {
            infoLabel.setText(s.spotCode() + " · " + e.getMessage());
        }
    }

    // ── 범례와 이름 ─────────────────────────────────
    private JPanel createLegend() {
        JPanel legend = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        legend.add(new JLabel("범례:"));
        for (SpotType t : SpotType.values()) {
            legend.add(swatch(COLORS.get(t)[0]));
            legend.add(swatch(COLORS.get(t)[1]));
            legend.add(new JLabel(spotTypeName(t) + " (빈/점유)"));
        }
        return legend;
    }

    private JLabel swatch(Color color) {
        JLabel l = new JLabel("    ");
        l.setOpaque(true);
        l.setBackground(color);
        l.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        return l;
    }

    private String spotTypeName(SpotType t) {
        return switch (t) {
            case GENERAL -> "일반";
            case LARGE -> "대형";
            case COMPACT -> "경차";
            case EV -> "전기차";
        };
    }

    private String vehicleTypeName(VehicleType t) {
        return switch (t) {
            case CAR -> "일반 승용차";
            case COMPACT -> "경차";
            case ELECTRIC -> "전기차";
            case TRUCK -> "트럭";
        };
    }
}
