package ui;

import dto.RecordQuery;
import exception.InvalidInputException;
import model.ParkingRecord;
import model.VehicleType;
import service.ParkingService;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

public class RecordPanel extends JPanel {

    private final ParkingService service;

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MM/dd HH:mm");

    // 차종 콤보박스: 맨 앞 "전체"는 조건 없음(null)
    private static final String[] TYPE_LABELS = {"전체", "일반 승용차", "경차", "전기차", "트럭"};
    private static final VehicleType[] TYPE_VALUES = {
            null, VehicleType.CAR, VehicleType.COMPACT, VehicleType.ELECTRIC, VehicleType.TRUCK};

    // 검색 조건
    private final JTextField plateField = new JTextField(8);
    private final DateField fromField = new DateField();
    private final DateField toField = new DateField();
    private final JComboBox<String> typeBox = new JComboBox<>(TYPE_LABELS);
    private final JButton searchButton = new JButton("검색");
    private final JButton resetButton = new JButton("초기화");

    // 결과 표
    private static final String[] COLUMNS = {"번호", "차량번호", "차종", "자리", "입차", "출차", "요금", "상태"};
    private final DefaultTableModel tableModel = new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(tableModel);

    private final JLabel summaryLabel = new JLabel(" ");

    public RecordPanel(ParkingService service) {
        this.service = service;

        setLayout(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        add(createSearchSection(), BorderLayout.NORTH);
        add(createTableSection(), BorderLayout.CENTER);
        add(summaryLabel, BorderLayout.SOUTH);

        searchButton.addActionListener(e -> search());
        resetButton.addActionListener(e -> {
            plateField.setText("");
            fromField.setText("");
            toField.setText("");
            typeBox.setSelectedIndex(0);
            search();
        });

        search();   // 처음에는 조건 없이 전체 기록
    }

    /** 탭을 열 때마다 호출: 지금 조건 그대로 다시 검색 */
    public void refresh() {
        search();
    }

    // ── 검색 ─────────────────────────────────────────
    private void search() {
        try {
            RecordQuery query = readQuery();
            List<ParkingRecord> records = service.searchRecords(query);
            showRecords(records);
        } catch (InvalidInputException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "입력 오류", JOptionPane.WARNING_MESSAGE);
        }
    }

    // 입력칸 → RecordQuery. 비어 있는 조건은 null (= 조건 없음)
    private RecordQuery readQuery() throws InvalidInputException {
        String plate = plateField.getText().replace(" ", "");
        LocalDate from = readDate(fromField, "시작일");
        LocalDate to = readDate(toField, "종료일");
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidInputException("시작일이 종료일보다 늦습니다.");
        }
        VehicleType type = TYPE_VALUES[typeBox.getSelectedIndex()];
        return new RecordQuery(plate.isEmpty() ? null : plate, from, to, type);
    }

    private LocalDate readDate(DateField field, String label) throws InvalidInputException {
        String text = field.getText().trim();
        if (text.isEmpty()) return null;
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidInputException(label + "은(는) 2026-12-03 형식으로 입력하세요.");
        }
    }

    private void showRecords(List<ParkingRecord> records) {
        tableModel.setRowCount(0);
        long total = 0;
        for (ParkingRecord r : records) {
            boolean parking = r.isParking();
            tableModel.addRow(new Object[]{
                    r.getId(),
                    r.getPlate(),
                    typeName(r.getType()),
                    r.getSpotCode(),
                    r.getInTime().format(TIME),
                    parking ? "-" : r.getOutTime().format(TIME),
                    parking ? "-" : String.format("%,d원", r.getFee()),
                    parking ? "주차 중" : "출차"});
            if (!parking) total += r.getFee();
        }
        summaryLabel.setText(String.format("검색 결과 %d건 · 출차 요금 합계 %,d원", records.size(), total));
    }

    private String typeName(VehicleType t) {
        return switch (t) {
            case CAR -> "일반 승용차";
            case COMPACT -> "경차";
            case ELECTRIC -> "전기차";
            case TRUCK -> "트럭";
        };
    }

    // ── 화면 배치 ─────────────────────────────────────
    private JPanel createSearchSection() {
        JPanel section = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        section.setBorder(BorderFactory.createTitledBorder("검색 조건 (비우면 전체, 차량번호는 일부만 입력해도 됨)"));
        section.add(new JLabel("차량번호"));
        section.add(plateField);
        section.add(new JLabel("기간"));
        section.add(fromField);
        section.add(new JLabel("~"));
        section.add(toField);
        section.add(new JLabel("차종"));
        section.add(typeBox);
        section.add(searchButton);
        section.add(resetButton);
        return section;
    }

    private JScrollPane createTableSection() {
        table.setRowHeight(28);
        table.getTableHeader().setReorderingAllowed(false);

        // 요금 열은 오른쪽 정렬 (금액은 끝자리를 맞춰야 읽기 쉬움)
        DefaultTableCellRenderer right = new DefaultTableCellRenderer();
        right.setHorizontalAlignment(SwingConstants.RIGHT);
        table.getColumnModel().getColumn(6).setCellRenderer(right);

        // 번호 열은 좁게
        table.getColumnModel().getColumn(0).setPreferredWidth(50);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createTitledBorder("입출차 기록"));
        return scroll;
    }
}
