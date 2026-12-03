package frontend;

import api.Receipt;
import api.SlotInfo;
import api.VehicleType;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static frontend.ParkingFrame.*;

/**
 * 오른쪽 사이드바: 실시간 현황(FR-10), 입력 영역(입차·출차·검색), 최근 입출차 기록(FR-11).
 * 입력 형식만 검사하고(명세서 5.1), 실제 처리는 콜백으로 ParkingFrame에 맡긴다.
 */
public class SidebarPanel extends JPanel {
    private static final long serialVersionUID = 1L;


    private static final String PLATE_PATTERN = "\\d{2,3}[가-힣] ?\\d{4}";
    private static final int W = 320;
    private static final int SUMMARY_Y = 0, SUMMARY_H = 200;
    private static final int INPUT_Y = 214, INPUT_H = 256;
    private static final int LOG_Y = 484;

    private final JTextField plateField = new PlateField();
    private VehicleType selectedType = VehicleType.CAR;
    private final List<TypeChip> typeChips = new ArrayList<>();
    private final JButton enterButton = new ActionButton("입차 등록", PRIMARY, Color.WHITE);
    private final JButton exitButton = new ActionButton("출차", new Color(0xFFEBEE), new Color(0xE53935));
    private final JButton searchButton = new ActionButton("검색", new Color(0xEEF2FF), PRIMARY);

    // 화면에 표시할 값
    private int totalSlots, occupiedSlots;
    private final List<LogLine> recentLogs = new ArrayList<>();
    private String message;
    private boolean messageIsError;

    /** 최근 기록 한 줄 (입차 또는 출차 이벤트) */
    private record LogLine(boolean entry, String plate, VehicleType type, LocalDateTime time, long fee) { }

    public SidebarPanel(BiConsumer<String, VehicleType> onEnter, Consumer<String> onExit, Consumer<String> onSearch) {
        setOpaque(false);
        setLayout(null);

        plateField.setBounds(20, INPUT_Y + 64, W - 40, 44);
        add(plateField);
        int x = 20;
        int[] widths = {88, 96, 86};
        for (VehicleType type : VehicleType.values()) {
            TypeChip chip = new TypeChip(type);
            chip.setBounds(x, INPUT_Y + 136, widths[type.ordinal()], 40);
            typeChips.add(chip);
            add(chip);
            x += widths[type.ordinal()] + 5;
        }
        enterButton.setBounds(20, INPUT_Y + 190, 136, 46);
        exitButton.setBounds(162, INPUT_Y + 190, 66, 46);
        searchButton.setBounds(234, INPUT_Y + 190, 66, 46);
        add(enterButton);
        add(exitButton);
        add(searchButton);

        enterButton.addActionListener(e -> onEnter.accept(plateField.getText(), selectedType));
        exitButton.addActionListener(e -> onExit.accept(plateField.getText()));
        searchButton.addActionListener(e -> onSearch.accept(plateField.getText()));
        plateField.addActionListener(e -> onEnter.accept(plateField.getText(), selectedType)); // Enter 키 = 입차
    }

    // ===== 외부(ParkingFrame)에서 호출하는 메서드 =====

    /** 점유율, 사용 중/빈 공간 수를 갱신한다 (FR-10). */
    public void updateSummary(List<SlotInfo> slots) {
        totalSlots = slots.size();
        occupiedSlots = (int) slots.stream().filter(SlotInfo::isOccupied).count();
        repaint();
    }

    /**
     * 최근 입출차 기록 최대 5건을 갱신한다 (FR-11).
     * 현재 주차 차량의 입차 시각과, 완료 기록의 입차·출차 시각을 합쳐 최신순으로 정렬한다.
     */
    public void updateRecentLogs(List<SlotInfo> slots, List<Receipt> history) {
        List<LogLine> all = new ArrayList<>();
        for (SlotInfo s : slots) {
            if (s.isOccupied()) all.add(new LogLine(true, s.getPlate(), s.getType(), s.getEntryTime(), 0));
        }
        for (Receipt r : history) {
            all.add(new LogLine(false, r.getPlate(), r.getType(), r.getExitTime(), r.getFee()));
            all.add(new LogLine(true, r.getPlate(), r.getType(), r.getEntryTime(), 0));
        }
        all.sort(Comparator.comparing(LogLine::time).reversed());
        recentLogs.clear();
        recentLogs.addAll(all.subList(0, Math.min(5, all.size())));
        repaint();
    }

    /** 차량번호 형식 검사: 숫자 2~3자리 + 한글 1자 + 숫자 4자리 (명세서 5.1) */
    public boolean isValidPlate(String plate) {
        return plate != null && plate.trim().matches(PLATE_PATTERN);
    }

    /** 입력창 아래에 오류 안내를 빨간 글씨로 표시한다 (FR-13). */
    public void showInputError(String message) {
        this.message = message;
        this.messageIsError = true;
        repaint();
    }

    /** 입력창 아래에 처리 결과를 표시한다 (배정 공간, 출차 요금 등). */
    public void showNotice(String message) {
        this.message = message;
        this.messageIsError = false;
        repaint();
    }

    /** 애니메이션 중에는 입력을 막는다 (명세서 5.3). */
    public void setInputEnabled(boolean enabled) {
        plateField.setEnabled(enabled);
        enterButton.setEnabled(enabled);
        exitButton.setEnabled(enabled);
        searchButton.setEnabled(enabled);
        for (TypeChip chip : typeChips) chip.setEnabled(enabled);
        if (enabled) {
            plateField.setText("");
            plateField.requestFocusInWindow();
        }
        repaint();
    }

    // ===== 그리기 =====

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        applyHints(g);
        paintSummary(g);
        paintInputCard(g);
        paintLogs(g);
        g.dispose();
    }

    private void paintSummary(Graphics2D g) {
        int y = SUMMARY_Y;
        drawCard(g, 0, y, W, SUMMARY_H);
        g.setColor(TEXT);
        g.setFont(font(Font.BOLD, 15));
        g.drawString("실시간 현황", 20, y + 32);
        g.setColor(GREEN);
        g.fillOval(W - 62, y + 22, 8, 8);
        g.setFont(font(Font.BOLD, 11));
        g.drawString("LIVE", W - 50, y + 31);

        int percent = totalSlots == 0 ? 0 : Math.round(occupiedSlots * 100f / totalSlots);
        g.setColor(TEXT);
        g.setFont(font(Font.BOLD, 40));
        g.drawString(percent + "%", 18, y + 84);
        int px = 20 + g.getFontMetrics().stringWidth(percent + "%") + 10;
        g.setFont(font(Font.PLAIN, 12));
        g.setColor(SUB);
        g.drawString("점유율", px, y + 64);
        g.setColor(TEXT);
        g.setFont(font(Font.BOLD, 13));
        g.drawString(occupiedSlots + " / " + totalSlots + "면 사용 중", px, y + 82);

        for (int i = 0; i < totalSlots; i++) { // 공간 1개 = 막대 1칸
            g.setColor(i < occupiedSlots ? RED : new Color(0xDDF4E8));
            g.fillRect(20 + i * 7, y + 98, 5, 14);
        }

        String[][] items = {{"빈자리", String.valueOf(totalSlots - occupiedSlots)},
                {"사용 중", String.valueOf(occupiedSlots)}, {"전체 공간", totalSlots + "면"}};
        int[] cx = {20, 104, 186};
        for (int i = 0; i < items.length; i++) {
            g.setFont(font(Font.PLAIN, 12));
            g.setColor(SUB);
            g.drawString(items[i][0], cx[i], y + 146);
            g.setFont(font(Font.BOLD, 17));
            g.setColor(i == 0 ? GREEN : TEXT);
            g.drawString(items[i][1], cx[i], y + 172);
        }
        g.setColor(LINE);
        g.fillRect(94, y + 132, 1, 46);
        g.fillRect(176, y + 132, 1, 46);
    }

    private void paintInputCard(Graphics2D g) {
        int y = INPUT_Y;
        drawCard(g, 0, y, W, INPUT_H);
        g.setColor(TEXT);
        g.setFont(font(Font.BOLD, 15));
        g.drawString("입차 · 출차 · 검색", 20, y + 32);
        g.setColor(SUB);
        g.setFont(font(Font.PLAIN, 12));
        g.drawString("번호판을 입력하고 원하는 작업을 누르세요", 20, y + 52);
        if (message != null) {
            g.setColor(messageIsError ? RED : GREEN);
            g.setFont(font(Font.BOLD, 11));
            g.drawString((messageIsError ? "⚠ " : "✓ ") + message, 22, y + 125);
        }
    }

    private void paintLogs(Graphics2D g) {
        int y = LOG_Y;
        drawCard(g, 0, y, W, getHeight() - y);
        g.setColor(TEXT);
        g.setFont(font(Font.BOLD, 15));
        g.drawString("최근 입출차", 20, y + 32);

        int rowY = y + 46;
        for (int i = 0; i < recentLogs.size(); i++) {
            LogLine log = recentLogs.get(i);
            Color c = log.entry() ? GREEN : RED;
            g.setColor(alpha(c, 30));
            g.fillRoundRect(20, rowY + 4, 32, 30, 10, 10);
            g.setColor(c);
            g.setFont(font(Font.BOLD, 10));
            String tag = log.entry() ? "IN" : "OUT";
            g.drawString(tag, 36 - g.getFontMetrics().stringWidth(tag) / 2, rowY + 23);
            g.setColor(TEXT);
            g.setFont(font(Font.BOLD, 14));
            g.drawString(log.plate(), 64, rowY + 18);
            g.setColor(SUB);
            g.setFont(font(Font.PLAIN, 11));
            g.drawString(String.format("%s · %02d:%02d", typeLabel(log.type()), log.time().getHour(),
                    log.time().getMinute()), 64, rowY + 34);
            String right = log.entry() ? "입차" : String.format("+₩%,d", log.fee());
            g.setFont(font(Font.BOLD, log.entry() ? 12 : 14));
            g.setColor(log.entry() ? SUB : GREEN);
            g.drawString(right, W - 20 - g.getFontMetrics().stringWidth(right), rowY + 25);
            if (i < recentLogs.size() - 1) {
                g.setColor(LINE);
                g.fillRect(64, rowY + 41, W - 84, 1);
            }
            rowY += 40;
        }
        if (recentLogs.isEmpty()) {
            g.setColor(SUB);
            g.setFont(font(Font.PLAIN, 12));
            g.drawString("아직 기록이 없어요", 20, y + 70);
        }
    }

    // ===== 직접 그리는 입력 컴포넌트 =====

    /** 둥근 모서리와 안내 문구(placeholder)가 있는 번호판 입력창 */
    private static class PlateField extends JTextField {
        private static final long serialVersionUID = 1L;

        PlateField() {
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 14));
            setFont(font(Font.BOLD, 16));
            setForeground(TEXT);
            setCaretColor(PRIMARY);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            applyHints(g);
            g.setColor(isEnabled() ? new Color(0xF5F7FA) : new Color(0xECEEF2));
            g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g.setColor(hasFocus() ? PRIMARY : LINE);
            g.setStroke(new BasicStroke(hasFocus() ? 2f : 1.2f));
            g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 12, 12);
            g.dispose();
            super.paintComponent(g0);
            if (getText().isEmpty()) {
                Graphics2D g2 = (Graphics2D) g0.create();
                applyHints(g2);
                g2.setFont(font(Font.PLAIN, 14));
                g2.setColor(new Color(0xA9B0BC));
                g2.drawString("차량번호 (예: 12가 3456)", 14, getHeight() / 2 + 5);
                g2.dispose();
            }
        }
    }

    /** 차종 선택 버튼: 옆으로 눕힌 도트 아이콘 + 이름 */
    private class TypeChip extends JComponent {
        private static final long serialVersionUID = 1L;

        private final VehicleType type;
        private final BufferedImage icon;

        TypeChip(VehicleType type) {
            this.type = type;
            this.icon = LotPanel.iconFor(type);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (!isEnabled()) return;
                    selectedType = TypeChip.this.type;
                    SidebarPanel.this.repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            applyHints(g);
            boolean on = selectedType == type;
            g.setColor(on ? new Color(0xEEF2FF) : Color.WHITE);
            g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g.setColor(on ? PRIMARY : LINE);
            g.setStroke(new BasicStroke(on ? 2f : 1.2f));
            g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 12, 12);
            AffineTransform old = g.getTransform();
            g.translate(9 + icon.getHeight() / 2.0, getHeight() / 2.0);
            g.rotate(Math.PI / 2);
            g.drawImage(icon, -icon.getWidth() / 2, -icon.getHeight() / 2, null);
            g.setTransform(old);
            g.setFont(font(Font.BOLD, 12));
            g.setColor(!isEnabled() ? SUB : on ? PRIMARY : TEXT);
            g.drawString(typeLabel(type), 9 + icon.getHeight() + 6, getHeight() / 2 + 5);
            g.dispose();
        }
    }

    /** 둥근 배경색 버튼 (비활성화 시 회색) */
    private static class ActionButton extends JButton {
        private static final long serialVersionUID = 1L;

        private final Color background, foreground;

        ActionButton(String text, Color background, Color foreground) {
            super(text);
            this.background = background;
            this.foreground = foreground;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            applyHints(g);
            Color bg = !isEnabled() ? new Color(0xE3E6EB)
                    : getModel().isPressed() ? mix(background, Color.BLACK, 0.15)
                    : getModel().isRollover() ? mix(background, Color.BLACK, 0.07) : background;
            g.setColor(bg);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            g.setColor(isEnabled() ? foreground : SUB);
            g.setFont(font(Font.BOLD, 14));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(getText(), (getWidth() - fm.stringWidth(getText())) / 2,
                    (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
            g.dispose();
        }
    }
}
