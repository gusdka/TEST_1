package ui;

import dto.EntryRequest;
import dto.EntryResult;
import dto.Receipt;
import dto.RecordQuery;
import exception.InvalidInputException;
import exception.ParkingException;
import model.ParkingRecord;
import model.SpotType;
import model.VehicleType;
import service.ParkingService;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public class EntryPanel extends JPanel {

    private final ParkingService service;

    // SRS 7-1 입력 규칙
    private static final String PLATE_REGEX = "^\\d{2,3}[가-힣]\\d{4}$";          // 12가3456, 123가4567
    private static final String PHONE_REGEX = "^01[016789]-?\\d{3,4}-?\\d{4}$";   // 010-1234-5678

    // 콤보박스에 보일 한글 이름과 실제 enum 값 (같은 순서)
    private static final String[] TYPE_LABELS = {"일반 승용차", "경차", "전기차", "트럭"};
    private static final VehicleType[] TYPE_VALUES = {
            VehicleType.CAR, VehicleType.COMPACT, VehicleType.ELECTRIC, VehicleType.TRUCK};

    // 입차 입력
    private final JTextField plateField = new JTextField(10);
    private final JComboBox<String> typeBox = new JComboBox<>(TYPE_LABELS);
    private final JTextField loadField = new JTextField(6);
    private final JCheckBox dieselCheck = new JCheckBox("디젤");
    private final JTextField nameField = new JTextField(8);
    private final JTextField phoneField = new JTextField(11);
    private final JCheckBox memberCheck = new JCheckBox("회원");
    private final JButton enterButton = new JButton("입차");

    // 출차 입력
    private final JTextField exitPlateField = new JTextField(10);
    private final JButton exitButton = new JButton("출차");

    // 결과 표시
    private final JLabel resultLabel = new JLabel("차량 정보를 입력하세요.");

    // 오른쪽: 지금 빈자리 + 최근 입출차
    private static final int RECENT_COUNT = 10;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MM/dd HH:mm");
    private final JLabel[] emptyNumbers = new JLabel[SpotType.values().length];
    private final DefaultTableModel recentModel = new DefaultTableModel(
            new String[]{"시각", "구분", "차량번호", "자리", "요금"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) { return false; }
    };

    public EntryPanel(ParkingService service) {
        this.service = service;

        setLayout(new BorderLayout(16, 0));
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        // 왼쪽: 입차 · 출차 · 결과 (위에서 아래로 쌓기)
        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.add(fitHeight(createEntrySection()));
        form.add(Box.createVerticalStrut(12));
        form.add(fitHeight(createExitSection()));
        form.add(Box.createVerticalStrut(12));
        form.add(fitHeight(createResultSection()));
        form.add(Box.createVerticalStrut(12));
        form.add(fitHeight(createGuideSection()));
        form.add(Box.createVerticalGlue());                     // 남는 공간은 아래로
        form.setPreferredSize(new Dimension(560, 0));             // 왼쪽 폭 고정
        add(form, BorderLayout.WEST);

        // 오른쪽: 지금 빈자리 + 최근 입출차 (남는 폭을 모두 차지)
        add(createStatusSection(), BorderLayout.CENTER);

        // 차종을 바꿀 때마다 칸 상태 갱신
        typeBox.addActionListener(e -> updateFieldsByType());
        updateFieldsByType();   // 처음 화면도 "일반 승용차" 기준으로 맞춰 두기

        // 버튼 연결
        enterButton.addActionListener(e -> onEnter());
        exitButton.addActionListener(e -> onExit());

        refresh();
    }

    /** 오른쪽 현황을 서비스에서 다시 읽는다 (입차·출차 직후, 탭을 열 때) */
    public void refresh() {
        // 빈자리 수
        Map<SpotType, Integer> counts = service.getEmptyCounts();
        for (SpotType t : SpotType.values()) {
            emptyNumbers[t.ordinal()].setText(String.valueOf(counts.getOrDefault(t, 0)));
        }

        // 최근 입출차: 입차와 출차를 각각 한 줄씩 만들어 시각 역순으로 10개
        recentModel.setRowCount(0);
        List<ParkingRecord> records = service.searchRecords(new RecordQuery(null, null, null, null));
        record Event(LocalDateTime time, String kind, ParkingRecord r) {}
        records.stream()
                .<Event>mapMulti((r, out) -> {
                    out.accept(new Event(r.getInTime(), "입차", r));
                    if (!r.isParking()) out.accept(new Event(r.getOutTime(), "출차", r));
                })
                .sorted(Comparator.comparing(Event::time).reversed())
                .limit(RECENT_COUNT)
                .forEach(ev -> recentModel.addRow(new Object[]{
                        ev.time().format(TIME), ev.kind(), ev.r().getPlate(), ev.r().getSpotCode(),
                        ev.kind().equals("출차") ? String.format("%,d원", ev.r().getFee()) : ""}));
    }

    // 지금 선택된 차종 (화면의 한글 이름 -> enum)
    private VehicleType selectedType() {
        return TYPE_VALUES[typeBox.getSelectedIndex()];
    }

    // 입력 칸 동작 표 (SRS 11장)
    private void updateFieldsByType() {
        VehicleType type = selectedType();

        boolean truck = (type == VehicleType.TRUCK);
        loadField.setEnabled(truck);
        if (!truck) loadField.setText("");

        if (type == VehicleType.CAR) {
            dieselCheck.setEnabled(true);       // 사용자가 고를 수 있음
            dieselCheck.setSelected(false);     // 이전 차종의 체크 상태 초기화
        } else {
            dieselCheck.setEnabled(false);      // 고정
            dieselCheck.setSelected(truck);     // 트럭이면 체크, 경차·전기차면 해제
        }
    }

    // ── 입차 ─────────────────────────────────────────
    private void onEnter() {
        try {
            EntryRequest request = readEntryRequest();       // 1) 화면 입력 검증
            EntryResult result = service.enter(request);     // 2) 서비스 호출

            String msg = result.spotCode() + "에 배정되었습니다.";
            if (result.fallback()) msg += " (전용 구역이 가득 차 대체 구역 배정)";
            resultLabel.setText(msg);
            clearEntryFields();
            refresh();
        } catch (ParkingException e) {                       // 3) 화면 검증 오류 + 백엔드 오류를 한 곳에서
            showError(e.getMessage());
        }
    }

    // 입력칸 -> EntryRequest. 규칙을 어기면 InvalidInputException
    private EntryRequest readEntryRequest() throws InvalidInputException {
        String plate = readPlate(plateField);
        VehicleType type = selectedType();

        int loadKg = 0;
        if (type == VehicleType.TRUCK) {
            loadKg = readInt(loadField, "적재량", 0, 30000);
        }

        String name = nameField.getText().trim();
        if (name.isEmpty() || name.length() > 20) {
            throw new InvalidInputException("운전자 이름은 1~20자로 입력하세요.");
        }
        if (name.contains(",")) {
            throw new InvalidInputException("이름에 쉼표(,)를 쓸 수 없습니다.");
        }

        String phone = phoneField.getText().trim();
        if (!phone.isEmpty() && !phone.matches(PHONE_REGEX)) {
            throw new InvalidInputException("연락처 형식이 올바르지 않습니다 (예: 010-1234-5678).");
        }

        return new EntryRequest(plate, type, dieselCheck.isSelected(),
                0, loadKg,                                    // 무게는 입력받지 않고 0
                name, phone.isEmpty() ? null : phone, memberCheck.isSelected());
    }

    // ── 출차 ─────────────────────────────────────────
    private void onExit() {
        try {
            String plate = readPlate(exitPlateField);
            Receipt r = service.exit(plate);

            resultLabel.setText(String.format("%s 출차 완료 · 주차 %d분 · 요금 %,d원",
                    r.plate(), r.minutes(), r.finalFee()));
            exitPlateField.setText("");
            refresh();

            // 영수증 창 띄우기 (owner = 이 패널이 들어 있는 메인 창)
            new ReceiptDialog(SwingUtilities.getWindowAncestor(this), r).setVisible(true);
        } catch (ParkingException e) {
            showError(e.getMessage());
        }
    }

    // ── 공통 도우미 ───────────────────────────────────
    private String readPlate(JTextField field) throws InvalidInputException {
        String plate = field.getText().replace(" ", "");    // 공백 제거
        if (!plate.matches(PLATE_REGEX)) {
            throw new InvalidInputException("차량번호 형식이 올바르지 않습니다 (예: 12가3456).");
        }
        return plate;
    }

    private int readInt(JTextField field, String label, int min, int max) throws InvalidInputException {
        try {
            int value = Integer.parseInt(field.getText().trim());
            if (value < min || value > max) throw new NumberFormatException();
            return value;
        } catch (NumberFormatException e) {
            throw new InvalidInputException(label + "은(는) " + min + "~" + max + " 사이 숫자로 입력하세요.");
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "입력 오류", JOptionPane.WARNING_MESSAGE);
    }

    private void clearEntryFields() {
        plateField.setText("");
        loadField.setText("");
        nameField.setText("");
        phoneField.setText("");
        memberCheck.setSelected(false);
        typeBox.setSelectedIndex(0);       // 일반 승용차로 되돌리면 updateFieldsByType()도 자동 호출
    }

    // ── 화면 배치 ─────────────────────────────────────
    private JPanel createGuideSection() {
        JPanel section = new JPanel(new GridLayout(0, 1, 0, 4));
        section.setBorder(BorderFactory.createTitledBorder("입력 안내"));
        String[] lines = {
                "· 차량번호: 12가3456 형식 (띄어쓰기는 자동으로 지워짐)",
                "· 트럭만 적재량(kg) 입력, 트럭은 디젤로 고정",
                "· 경차·전기차는 전용 구역이 차면 일반 구역에 배정",
                "· 입차 후 10분 이내 출차는 0원 (회차)",
                "· 정기권 차량은 출차 시 요금 면제"};
        for (String line : lines) section.add(row(new JLabel(line)));
        return section;
    }

    private JPanel createStatusSection() {
        // 위: 빈자리 숫자 4개
        JPanel counts = new JPanel(new GridLayout(1, SpotType.values().length, 12, 0));
        counts.setBorder(BorderFactory.createTitledBorder("지금 빈자리"));
        String[] names = {"일반", "대형", "경차", "전기차"};
        for (SpotType t : SpotType.values()) {
            JLabel number = new JLabel("0", SwingConstants.CENTER);
            number.setFont(number.getFont().deriveFont(Font.BOLD, 28f));
            emptyNumbers[t.ordinal()] = number;
            JPanel cell = new JPanel(new BorderLayout());
            cell.add(number, BorderLayout.CENTER);
            cell.add(new JLabel(names[t.ordinal()], SwingConstants.CENTER), BorderLayout.SOUTH);
            counts.add(cell);
        }

        // 아래: 최근 입출차 표
        JTable table = new JTable(recentModel);
        table.setRowHeight(26);
        table.getTableHeader().setReorderingAllowed(false);
        DefaultTableCellRenderer right = new DefaultTableCellRenderer();
        right.setHorizontalAlignment(SwingConstants.RIGHT);
        table.getColumnModel().getColumn(4).setCellRenderer(right);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createTitledBorder("최근 입출차 " + RECENT_COUNT + "건"));

        JPanel status = new JPanel(new BorderLayout(0, 12));
        status.add(counts, BorderLayout.NORTH);
        status.add(scroll, BorderLayout.CENTER);
        return status;
    }

    private JPanel createEntrySection() {
        JPanel section = new JPanel(new GridLayout(4, 1, 0, 6));   // 4줄
        section.setBorder(BorderFactory.createTitledBorder("입차"));

        section.add(row(new JLabel("차량번호"), plateField, new JLabel("차종"), typeBox));
        section.add(row(new JLabel("적재량(kg)"), loadField, dieselCheck));
        section.add(row(new JLabel("운전자"), nameField, new JLabel("연락처"), phoneField));
        section.add(row(memberCheck, enterButton));
        return section;
    }

    private JPanel createExitSection() {
        JPanel section = new JPanel(new GridLayout(1, 1));
        section.setBorder(BorderFactory.createTitledBorder("출차"));
        section.add(row(new JLabel("차량번호"), exitPlateField, exitButton));
        return section;
    }

    private JPanel createResultSection() {
        JPanel section = new JPanel(new GridLayout(1, 1));
        section.setBorder(BorderFactory.createTitledBorder("결과"));
        section.add(row(resultLabel));
        return section;
    }

    // BoxLayout은 섹션을 세로로 늘리므로, 높이를 내용만큼 고정
    private JPanel fitHeight(JPanel section) {
        section.setMaximumSize(new Dimension(Integer.MAX_VALUE, section.getPreferredSize().height));
        return section;
    }

    // 컴포넌트들을 왼쪽부터 한 줄로 나란히 놓는 도우미
    private JPanel row(JComponent... components) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        for (JComponent c : components) p.add(c);
        return p;
    }
}
