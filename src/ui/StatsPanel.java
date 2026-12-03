package ui;

import model.VehicleType;
import service.ParkingService;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

public class StatsPanel extends JPanel {

    private final ParkingService service;

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MM/dd (E)", Locale.KOREAN);   // 요일을 항상 한국어로

    // 조회 조건: 기본은 최근 7일
    private final DateField fromField = new DateField(LocalDate.now().minusDays(6).toString());
    private final DateField toField = new DateField(LocalDate.now().toString());
    private final JButton searchButton = new JButton("조회");
    private final DateField chartDateField = new DateField(LocalDate.now().toString());
    private final JButton chartButton = new JButton("그래프 보기");

    // 일별 매출 표
    private final DefaultTableModel dailyModel = readOnlyModel("날짜", "매출");
    private final JTable dailyTable = new JTable(dailyModel);
    private final JLabel dailyTotalLabel = new JLabel(" ");

    // 차종별 매출 표
    private final DefaultTableModel typeModel = readOnlyModel("차종", "매출", "비율");
    private final JTable typeTable = new JTable(typeModel);

    // 시간대별 입차 그래프
    private final HourlyChart chart = new HourlyChart();

    public StatsPanel(ParkingService service) {
        this.service = service;

        setLayout(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        add(createConditionSection(), BorderLayout.NORTH);

        JPanel tables = new JPanel(new GridLayout(1, 2, 12, 0));
        tables.add(createDailySection());
        tables.add(createTypeSection());

        JPanel center = new JPanel(new GridLayout(2, 1, 0, 12));
        center.add(tables);
        center.add(createChartSection());
        add(center, BorderLayout.CENTER);

        searchButton.addActionListener(e -> loadSales());
        chartButton.addActionListener(e -> loadChart());

        refresh();
    }

    /** 탭을 열 때마다 호출 */
    public void refresh() {
        loadSales();
        loadChart();
    }

    // ── 매출 ─────────────────────────────────────────
    private void loadSales() {
        LocalDate from = parse(fromField, "시작일");
        LocalDate to = parse(toField, "종료일");
        if (from == null || to == null) return;
        if (from.isAfter(to)) {
            showError("시작일이 종료일보다 늦습니다.");
            return;
        }

        // 일별 매출 (TreeMap으로 감싸서 날짜 오름차순 보장)
        dailyModel.setRowCount(0);
        Map<LocalDate, Integer> daily = new TreeMap<>(service.getDailySales(from, to));
        int total = 0;
        for (Map.Entry<LocalDate, Integer> e : daily.entrySet()) {
            dailyModel.addRow(new Object[]{e.getKey().format(DAY), won(e.getValue())});
            total += e.getValue();
        }
        dailyTotalLabel.setText("기간 합계 " + won(total));

        // 차종별 매출 + 비율
        typeModel.setRowCount(0);
        Map<VehicleType, Integer> byType = service.getSalesByType(from, to);
        int typeTotal = byType.values().stream().mapToInt(Integer::intValue).sum();
        for (VehicleType t : VehicleType.values()) {
            int amount = byType.getOrDefault(t, 0);
            String ratio = typeTotal == 0 ? "-" : (amount * 100 / typeTotal) + "%";
            typeModel.addRow(new Object[]{typeName(t), won(amount), ratio});
        }
    }

    // ── 시간대별 그래프 ───────────────────────────────
    private void loadChart() {
        LocalDate date = parse(chartDateField, "그래프 날짜");
        if (date == null) return;
        chart.setData(service.getHourlyEntries(date), date);
    }

    // ── 도우미 ───────────────────────────────────────
    private LocalDate parse(DateField field, String label) {
        try {
            return LocalDate.parse(field.getText().trim());
        } catch (DateTimeParseException e) {
            showError(label + "은(는) 2026-12-03 형식으로 입력하세요.");
            return null;
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "입력 오류", JOptionPane.WARNING_MESSAGE);
    }

    private static String won(int amount) {
        return String.format("%,d원", amount);
    }

    private static String typeName(VehicleType t) {
        return switch (t) {
            case CAR -> "일반 승용차";
            case COMPACT -> "경차";
            case ELECTRIC -> "전기차";
            case TRUCK -> "트럭";
        };
    }

    private static DefaultTableModel readOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
    }

    // ── 화면 배치 ─────────────────────────────────────
    private JPanel createConditionSection() {
        JPanel section = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        section.setBorder(BorderFactory.createTitledBorder("매출 조회 기간"));
        section.add(new JLabel("기간"));
        section.add(fromField);
        section.add(new JLabel("~"));
        section.add(toField);
        section.add(searchButton);
        return section;
    }

    private JPanel createDailySection() {
        styleTable(dailyTable, 1);
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setBorder(BorderFactory.createTitledBorder("일별 매출"));
        p.add(new JScrollPane(dailyTable), BorderLayout.CENTER);
        p.add(dailyTotalLabel, BorderLayout.SOUTH);
        return p;
    }

    private JPanel createTypeSection() {
        styleTable(typeTable, 1, 2);
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(BorderFactory.createTitledBorder("차종별 매출"));
        p.add(new JScrollPane(typeTable), BorderLayout.CENTER);
        return p;
    }

    private JPanel createChartSection() {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setBorder(BorderFactory.createTitledBorder("시간대별 입차 건수"));
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        top.add(new JLabel("날짜"));
        top.add(chartDateField);
        top.add(chartButton);
        p.add(top, BorderLayout.NORTH);
        p.add(chart, BorderLayout.CENTER);
        return p;
    }

    // 금액·비율 열은 오른쪽 정렬
    private void styleTable(JTable table, int... rightColumns) {
        table.setRowHeight(26);
        table.getTableHeader().setReorderingAllowed(false);
        DefaultTableCellRenderer right = new DefaultTableCellRenderer();
        right.setHorizontalAlignment(SwingConstants.RIGHT);
        for (int c : rightColumns) table.getColumnModel().getColumn(c).setCellRenderer(right);
    }

    // ── 막대 그래프 (직접 그리기) ───────────────────────
    private static class HourlyChart extends JPanel {
        private static final Color BAR = new Color(0x6FA8DC);
        private static final Color PEAK = new Color(0xF28C28);
        private static final Color GRID = new Color(0xDDDDDD);

        private int[] counts = new int[24];

        void setData(int[] counts, LocalDate date) {
            this.counts = (counts != null && counts.length == 24) ? counts : new int[24];
            repaint();                                  // 다시 그려 달라고 요청
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int left = 40, right = 16, top = 20, bottom = 28;
            int w = getWidth() - left - right;
            int h = getHeight() - top - bottom;
            if (w <= 0 || h <= 0) return;

            int max = 0, peakHour = -1;
            for (int i = 0; i < 24; i++) {
                if (counts[i] > max) { max = counts[i]; peakHour = i; }
            }
            int step = Math.max(1, (max + 3) / 4);         // 눈금 4칸이 정수로 떨어지게
            int scale = step * 4;

            // 가로 눈금선과 왼쪽 숫자
            g.setFont(g.getFont().deriveFont(11f));
            for (int i = 0; i <= 4; i++) {
                int y = top + h - h * i / 4;
                g.setColor(GRID);
                g.drawLine(left, y, left + w, y);
                g.setColor(Color.DARK_GRAY);
                String label = String.valueOf(step * i);
                g.drawString(label, left - 8 - g.getFontMetrics().stringWidth(label), y + 4);
            }

            // 막대 24개
            double slot = w / 24.0;
            int barW = (int) (slot * 0.7);
            for (int i = 0; i < 24; i++) {
                int barH = (int) ((double) counts[i] / scale * h);
                int x = (int) (left + slot * i + (slot - barW) / 2);
                int y = top + h - barH;
                g.setColor(i == peakHour ? PEAK : BAR);
                g.fillRect(x, y, barW, barH);

                g.setColor(Color.DARK_GRAY);
                if (counts[i] > 0) {                       // 막대 위 숫자
                    String v = String.valueOf(counts[i]);
                    g.drawString(v, x + (barW - g.getFontMetrics().stringWidth(v)) / 2, y - 3);
                }
                if (i % 3 == 0) {                          // 아래 시각 (3시간마다)
                    String t = i + "시";
                    g.drawString(t, (int) (left + slot * i + (slot - g.getFontMetrics().stringWidth(t)) / 2), top + h + 16);
                }
            }

            // 최다 시간대는 색 + 글자로 표시
            if (peakHour >= 0) {
                g.setColor(PEAK.darker());
                g.drawString("최다 " + peakHour + "시 (" + max + "건)", left + 4, top + 12);
            } else {
                g.setColor(Color.GRAY);
                g.drawString("이 날짜에는 입차 기록이 없습니다.", left + 4, top + 12);
            }
        }
    }
}
