package ui;

import dto.Receipt;

import javax.swing.*;
import java.awt.*;
import java.time.format.DateTimeFormatter;

/** 출차 영수증 창. Receipt에 담긴 값만 보여주고, 계산은 하지 않는다. */
public class ReceiptDialog extends JDialog {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MM/dd HH:mm");

    public ReceiptDialog(Window owner, Receipt r) {
        super(owner, "영수증", ModalityType.APPLICATION_MODAL);   // 닫기 전까지 뒤 화면 조작 불가

        JPanel body = new JPanel(new GridBagLayout());
        body.setBorder(BorderFactory.createEmptyBorder(16, 20, 12, 20));

        int row = 0;
        row = addRow(body, row, "차량번호", r.plate());
        row = addRow(body, row, "주차 위치", r.spotCode());
        row = addRow(body, row, "입차", r.inTime().format(TIME));
        row = addRow(body, row, "출차", r.outTime().format(TIME));
        row = addRow(body, row, "주차 시간", formatMinutes(r.minutes()));
        row = addSeparator(body, row);

        if (r.passApplied()) {
            row = addRow(body, row, "정기권", "유효 (요금 면제)");
        } else {
            row = addRow(body, row, "기본 요금", won(r.baseFee()));
            if (r.surchargeAmount() > 0) {
                String reason = String.join(", ", r.surchargeReasons());
                row = addRow(body, row, "할증 (" + reason + ")", "+" + won(r.surchargeAmount()));
            }
            if (r.discountAmount() > 0) {
                row = addRow(body, row, "할인 (" + r.discountReason() + ")", "−" + won(r.discountAmount()));
            }
        }
        row = addSeparator(body, row);

        JLabel totalLabel = new JLabel("최종 요금");
        JLabel totalValue = new JLabel(won(r.finalFee()));
        Font big = totalValue.getFont().deriveFont(Font.BOLD, 20f);
        totalLabel.setFont(big);
        totalValue.setFont(big);
        place(body, totalLabel, 0, row, GridBagConstraints.WEST);
        place(body, totalValue, 1, row, GridBagConstraints.EAST);

        JButton ok = new JButton("확인");
        ok.addActionListener(e -> dispose());                    // 창 닫기
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(ok);

        setLayout(new BorderLayout());
        add(body, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(ok);                      // Enter 키로 닫기

        pack();                                                  // 내용에 맞게 크기 자동 조절
        setResizable(false);
        setLocationRelativeTo(owner);                            // 메인 창 가운데에 띄우기
    }

    // ── 배치 도우미 ─────────────────────────────────
    private int addRow(JPanel p, int row, String label, String value) {
        place(p, new JLabel(label), 0, row, GridBagConstraints.WEST);
        place(p, new JLabel(value), 1, row, GridBagConstraints.EAST);
        return row + 1;
    }

    private int addSeparator(JPanel p, int row) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = row;
        c.gridwidth = 2;                          // 두 칸에 걸쳐서
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(8, 0, 8, 0);
        p.add(new JSeparator(), c);
        return row + 1;
    }

    private void place(JPanel p, JComponent comp, int col, int row, int anchor) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = col;
        c.gridy = row;
        c.anchor = anchor;
        c.weightx = (col == 0) ? 1 : 0;           // 왼쪽 글자는 늘어나고, 오른쪽 금액은 끝에 붙게
        c.insets = new Insets(3, 0, 3, col == 0 ? 24 : 0);
        p.add(comp, c);
    }

    // ── 표시 형식 ──────────────────────────────────
    private String won(int amount) {
        return String.format("%,d원", amount);
    }

    private String formatMinutes(long minutes) {
        long days = minutes / 1440;
        long hours = minutes % 1440 / 60;
        long mins = minutes % 60;
        if (days > 0) return String.format("%d일 %d시간 %d분", days, hours, mins);
        return String.format("%d시간 %d분", hours, mins);
    }
}
