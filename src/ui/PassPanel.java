package ui;

import exception.InvalidInputException;
import exception.ParkingException;
import model.Pass;
import service.ParkingService;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class PassPanel extends JPanel {

    private final ParkingService service;

    private static final String PLATE_REGEX = "^\\d{2,3}[가-힣]\\d{4}$";
    private static final int EXPIRING_DAYS = 3;                 // SRS: 만료 3일 이내 강조
    private static final Color EXPIRING_BG = new Color(0xFFE6CC);
    private static final Color EXPIRED_BG = new Color(0xE0E0E0);

    // 등록 입력
    private final JTextField plateField = new JTextField(10);
    private final JTextField startField = new JTextField(LocalDate.now().toString(), 9);
    private final JSpinner monthSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 12, 1));
    private final JButton registerButton = new JButton("등록");

    // 연장 입력
    private final JSpinner extendSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 12, 1));
    private final JButton extendButton = new JButton("연장");

    // 목록
    private static final String[] COLUMNS = {"차량번호", "시작일", "종료일", "남은 일수", "상태"};
    private final DefaultTableModel tableModel = new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) { return false; }   // 표는 보기 전용
    };
    private final JTable table = new JTable(tableModel);

    private final JLabel resultLabel = new JLabel("정기권을 등록하거나, 목록에서 선택해 연장하세요.");

    public PassPanel(ParkingService service) {
        this.service = service;

        setLayout(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        add(createFormSection(), BorderLayout.NORTH);
        add(createTableSection(), BorderLayout.CENTER);
        add(resultLabel, BorderLayout.SOUTH);

        registerButton.addActionListener(e -> onRegister());
        extendButton.addActionListener(e -> onExtend());

        refresh();
    }

    /** 탭을 열 때마다 호출: 서비스에서 목록을 다시 읽는다 */
    public void refresh() {
        tableModel.setRowCount(0);                               // 기존 행 지우기
        LocalDate today = LocalDate.now();

        Set<String> expiring = service.getExpiringPasses(EXPIRING_DAYS).stream()
                .map(Pass::getPlate)
                .collect(Collectors.toSet());

        List<Pass> passes = service.getPasses();
        for (Pass p : passes) {
            long daysLeft = ChronoUnit.DAYS.between(today, p.getEnd());
            String status;
            if (daysLeft < 0) status = "만료";
            else if (expiring.contains(p.getPlate())) status = "만료 임박";
            else status = "유효";
            tableModel.addRow(new Object[]{
                    p.getPlate(), p.getStart(), p.getEnd(),
                    daysLeft < 0 ? "-" : daysLeft + "일", status});
        }
    }

    // ── 등록 ─────────────────────────────────────────
    private void onRegister() {
        try {
            String plate = readPlate();
            LocalDate start = readStartDate();
            int months = (Integer) monthSpinner.getValue();

            Pass p = service.registerPass(plate, start, months);
            resultLabel.setText(p.getPlate() + " 정기권이 " + p.getEnd() + "까지 등록되었습니다.");
            plateField.setText("");
            refresh();
        } catch (ParkingException e) {
            showError(e.getMessage());
        }
    }

    // ── 연장 ─────────────────────────────────────────
    private void onExtend() {
        int row = table.getSelectedRow();
        if (row < 0) {
            showError("연장할 정기권을 목록에서 먼저 선택하세요.");
            return;
        }
        String plate = (String) tableModel.getValueAt(row, 0);
        int months = (Integer) extendSpinner.getValue();
        try {
            Pass p = service.extendPass(plate, months);
            resultLabel.setText(p.getPlate() + " 정기권이 " + p.getEnd() + "까지 연장되었습니다.");
            refresh();
        } catch (ParkingException e) {
            showError(e.getMessage());
        }
    }

    // ── 입력 읽기 ─────────────────────────────────────
    private String readPlate() throws InvalidInputException {
        String plate = plateField.getText().replace(" ", "");
        if (!plate.matches(PLATE_REGEX)) {
            throw new InvalidInputException("차량번호 형식이 올바르지 않습니다 (예: 12가3456).");
        }
        return plate;
    }

    private LocalDate readStartDate() throws InvalidInputException {
        try {
            return LocalDate.parse(startField.getText().trim());   // 2026-12-03 형식
        } catch (DateTimeParseException e) {
            throw new InvalidInputException("시작일은 2026-12-03 형식으로 입력하세요.");
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "입력 오류", JOptionPane.WARNING_MESSAGE);
    }

    // ── 화면 배치 ─────────────────────────────────────
    private JPanel createFormSection() {
        JPanel section = new JPanel(new GridLayout(2, 1, 0, 6));
        section.setBorder(BorderFactory.createTitledBorder("정기권 등록·연장"));
        section.add(row(new JLabel("차량번호"), plateField, new JLabel("시작일"), startField,
                new JLabel("기간"), monthSpinner, new JLabel("개월"), registerButton));
        section.add(row(new JLabel("목록에서 선택한 정기권을"), extendSpinner, new JLabel("개월"), extendButton));
        return section;
    }

    private JScrollPane createTableSection() {
        table.setRowHeight(28);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        table.setDefaultRenderer(Object.class, new StatusRenderer());

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createTitledBorder("정기권 목록 (주황 = 만료 " + EXPIRING_DAYS + "일 이내, 회색 = 만료)"));
        return scroll;
    }

    private JPanel row(JComponent... components) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        for (JComponent c : components) p.add(c);
        return p;
    }

    // 상태 열 값에 따라 행 전체 배경색을 칠하는 렌더러
    private class StatusRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                       boolean focus, int row, int col) {
            Component c = super.getTableCellRendererComponent(t, value, selected, focus, row, col);
            if (!selected) {
                Object status = tableModel.getValueAt(row, 4);
                if ("만료 임박".equals(status)) c.setBackground(EXPIRING_BG);
                else if ("만료".equals(status)) c.setBackground(EXPIRED_BG);
                else c.setBackground(Color.WHITE);
            }
            return c;
        }
    }
}
