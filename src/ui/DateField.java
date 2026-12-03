package ui;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;

/**
 * 날짜 입력칸 + [달력] 버튼.
 * 직접 입력(2026-12-03)도 되고, 버튼을 누르면 뜨는 달력에서 고를 수도 있다.
 */
public class DateField extends JPanel {

    private static final String[] WEEKDAYS = {"일", "월", "화", "수", "목", "금", "토"};
    private static final Color TODAY_BG = new Color(0xFFE6CC);
    private static final Color SELECTED_BG = new Color(0x6FA8DC);

    private final JTextField field;
    private final JButton button = new JButton("달력");
    private final JPopupMenu popup = new JPopupMenu();
    private final JPanel calendarPanel = new JPanel(new BorderLayout(0, 6));

    private YearMonth shownMonth = YearMonth.now();   // 달력에 지금 보이는 달

    public DateField() {
        this("");
    }

    public DateField(String initialText) {
        field = new JTextField(initialText, 9);
        setLayout(new FlowLayout(FlowLayout.LEFT, 4, 0));
        setOpaque(false);
        add(field);
        add(button);

        calendarPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        popup.add(calendarPanel);

        button.addActionListener(e -> openCalendar());
    }

    // 다른 코드가 JTextField처럼 쓸 수 있게
    public String getText() { return field.getText(); }
    public void setText(String text) { field.setText(text); }

    // ── 달력 열기 ────────────────────────────────────
    private void openCalendar() {
        LocalDate current = parseOrNull(field.getText());
        shownMonth = YearMonth.from(current != null ? current : LocalDate.now());
        drawCalendar();
        popup.show(button, 0, button.getHeight());     // 버튼 바로 아래에
    }

    private void drawCalendar() {
        calendarPanel.removeAll();
        LocalDate selected = parseOrNull(field.getText());
        LocalDate today = LocalDate.now();

        // 위: [◀] 2026년 12월 [▶]
        JButton prev = new JButton("◀");
        JButton next = new JButton("▶");
        prev.addActionListener(e -> { shownMonth = shownMonth.minusMonths(1); drawCalendar(); });
        next.addActionListener(e -> { shownMonth = shownMonth.plusMonths(1); drawCalendar(); });
        JLabel title = new JLabel(shownMonth.getYear() + "년 " + shownMonth.getMonthValue() + "월", SwingConstants.CENTER);
        JPanel header = new JPanel(new BorderLayout());
        header.add(prev, BorderLayout.WEST);
        header.add(title, BorderLayout.CENTER);
        header.add(next, BorderLayout.EAST);

        // 가운데: 요일 1줄 + 날짜 6줄 = 7 × 7 칸
        JPanel grid = new JPanel(new GridLayout(7, 7, 2, 2));
        for (String w : WEEKDAYS) grid.add(new JLabel(w, SwingConstants.CENTER));

        int blanks = shownMonth.atDay(1).getDayOfWeek().getValue() % 7;   // 일요일 시작 기준 앞 빈칸
        for (int i = 0; i < blanks; i++) grid.add(new JLabel(""));

        for (int day = 1; day <= shownMonth.lengthOfMonth(); day++) {
            LocalDate date = shownMonth.atDay(day);
            JButton b = new JButton(String.valueOf(day));
            b.setMargin(new Insets(2, 2, 2, 2));
            if (date.equals(selected)) {
                b.setBackground(SELECTED_BG);
            } else if (date.equals(today)) {
                b.setBackground(TODAY_BG);
            }
            b.addActionListener(e -> pick(date));
            grid.add(b);
        }
        int used = 7 + blanks + shownMonth.lengthOfMonth();
        for (int i = used; i < 49; i++) grid.add(new JLabel(""));     // 남은 칸 채우기

        // 아래: [오늘] [지우기]
        JButton todayButton = new JButton("오늘");
        JButton clearButton = new JButton("지우기");
        todayButton.addActionListener(e -> pick(LocalDate.now()));
        clearButton.addActionListener(e -> { field.setText(""); popup.setVisible(false); });
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        footer.add(todayButton);
        footer.add(clearButton);

        calendarPanel.add(header, BorderLayout.NORTH);
        calendarPanel.add(grid, BorderLayout.CENTER);
        calendarPanel.add(footer, BorderLayout.SOUTH);
        calendarPanel.revalidate();
        calendarPanel.repaint();
        popup.pack();
    }

    private void pick(LocalDate date) {
        field.setText(date.toString());      // 2026-12-03 형식
        popup.setVisible(false);
    }

    private LocalDate parseOrNull(String text) {
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
