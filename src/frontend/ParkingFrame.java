package frontend;

import api.ParkingException;
import api.ParkingService;
import api.Receipt;
import api.SlotInfo;
import api.VehicleType;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 메인 창. 화면 배치와 사용자 요청 처리를 담당한다.
 * 프론트엔드 클래스 중 ParkingService를 아는 것은 이 클래스 하나뿐이며,
 * LotPanel과 SidebarPanel은 SlotInfo/Receipt 데이터만 받아서 그린다. (명세서 5.2, NFR-05)
 */
public class ParkingFrame extends JFrame {
    private static final long serialVersionUID = 1L;


    // ===== 공통 디자인 값 (세 화면 클래스가 함께 사용) =====
    static final Color BG = new Color(0xF2F4F7);
    static final Color TEXT = new Color(0x1F2430);
    static final Color SUB = new Color(0x7A8394);
    static final Color LINE = new Color(0xE3E7ED);
    static final Color PRIMARY = new Color(0x3E6BFA);
    static final Color GREEN = new Color(0x22B573);
    static final Color RED = new Color(0xEF5350);
    static final Color YELLOW = new Color(0xFFC83D);
    static final String FONT_NAME = pickFont();

    static final int FRAME_W = 1248, FRAME_H = 840;

    private final ParkingService service;
    private final LotPanel lotPanel;
    private final SidebarPanel sidebar;

    public ParkingFrame(ParkingService service) {
        super("ParkLot Manager - 주차장 관리 시스템");
        this.service = service;
        this.lotPanel = new LotPanel(this::showVehicleDetail, this::handleExit);
        this.sidebar = new SidebarPanel(this::handleEnter, this::handleExit, this::handleSearch);

        JPanel content = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                paintHeader((Graphics2D) g);
            }
        };
        content.setBackground(BG);
        content.setPreferredSize(new Dimension(FRAME_W, FRAME_H));
        lotPanel.setBounds(24, 84, LotPanel.LOT_W, LotPanel.LOT_H);
        sidebar.setBounds(904, 84, 320, LotPanel.LOT_H);
        content.add(lotPanel);
        content.add(sidebar);

        setContentPane(content);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setResizable(false);
        pack();
        setLocationRelativeTo(null);

        refreshAll();
        // 경과 시간·예상 요금·시계가 갱신되도록 30초마다 다시 불러온다 (애니메이션 중에는 건너뜀)
        new Timer(30_000, e -> { if (!lotPanel.isAnimating()) refreshAll(); }).start();
    }

    // ===== 사용자 요청 처리 =====

    /** 입차 (명세서 2.1) */
    public void handleEnter(String plate, VehicleType type) {
        if (lotPanel.isAnimating()) return;
        if (!sidebar.isValidPlate(plate)) {
            sidebar.showInputError("번호판 형식을 확인해 주세요 (예: 12가 3456)");
            return;
        }
        try {
            SlotInfo assigned = service.enter(plate.trim(), type);
            sidebar.setInputEnabled(false);
            sidebar.showNotice(assigned.getPlate() + " → " + assigned.getSlotId() + " 배정");
            lotPanel.showDetail(null);
            lotPanel.playEnter(assigned.getSlotId(), assigned.getType(), () -> {
                refreshAll();
                sidebar.setInputEnabled(true);
            });
        } catch (ParkingException e) {
            sidebar.showInputError(e.getMessage());
        }
    }

    /** 출차 (명세서 2.2). 사이드바 출차 버튼과 말풍선 출차 버튼이 모두 이 메서드를 호출한다. */
    public void handleExit(String plate) {
        if (lotPanel.isAnimating()) return;
        if (!sidebar.isValidPlate(plate)) {
            sidebar.showInputError("번호판 형식을 확인해 주세요 (예: 12가 3456)");
            return;
        }
        try {
            Receipt receipt = service.exit(plate.trim());
            sidebar.setInputEnabled(false);
            sidebar.showNotice(String.format("%s 출차 · %s · ₩%,d",
                    receipt.getPlate(), formatMinutes(receipt.getDurationMinutes()), receipt.getFee()));
            lotPanel.showDetail(null);
            // 백엔드는 이미 공간을 비웠지만, Receipt의 slotId와 type으로 차량을 출구까지 그린다 (명세서 5.3)
            lotPanel.playExit(receipt.getSlotId(), receipt.getType(), () -> {
                refreshAll();
                sidebar.setInputEnabled(true);
            });
        } catch (ParkingException e) {
            sidebar.showInputError(e.getMessage());
        }
    }

    /** 차량 검색 (명세서 2.3, FR-08) */
    public void handleSearch(String plate) {
        if (!sidebar.isValidPlate(plate)) {
            sidebar.showInputError("번호판 형식을 확인해 주세요 (예: 12가 3456)");
            return;
        }
        Optional<SlotInfo> found = service.findByPlate(plate.trim());
        if (found.isPresent()) {
            lotPanel.highlight(found.get().getSlotId());
            lotPanel.showDetail(found.get());
            sidebar.showNotice(found.get().getPlate() + " 차량은 " + found.get().getSlotId() + "에 있어요");
        } else {
            lotPanel.showDetail(null);
            sidebar.showInputError("주차 중인 차량이 아닙니다: " + plate.trim());
        }
    }

    /** 주차된 차량을 클릭했을 때: 최신 경과 시간·예상 요금으로 말풍선을 연다 (FR-09) */
    private void showVehicleDetail(String plate) {
        lotPanel.showDetail(service.findByPlate(plate).orElse(null));
    }

    /** 백엔드 상태로 화면 전체를 다시 그린다 (명세서 5.3) */
    public void refreshAll() {
        List<SlotInfo> slots = service.getSlots();
        List<Receipt> history = service.getHistory();
        lotPanel.updateSlots(slots);
        sidebar.updateSummary(slots);
        sidebar.updateRecentLogs(slots, history);
        String openPlate = lotPanel.getDetailPlate();
        if (openPlate != null) lotPanel.showDetail(service.findByPlate(openPlate).orElse(null));
        repaint();
    }

    // ===== 상단 헤더 =====

    private void paintHeader(Graphics2D g) {
        applyHints(g);
        g.setPaint(new GradientPaint(24, 18, mix(PRIMARY, Color.WHITE, 0.15), 24, 58, PRIMARY));
        g.fillRoundRect(24, 18, 40, 40, 12, 12);
        String[] logo = {"XXXX.", "X...X", "X...X", "XXXX.", "X....", "X...."}; // 도트 글자 P
        g.setColor(Color.WHITE);
        for (int y = 0; y < logo.length; y++)
            for (int x = 0; x < 5; x++)
                if (logo[y].charAt(x) == 'X') g.fillRect(34 + x * 4, 26 + y * 4, 4, 4);

        g.setColor(TEXT);
        g.setFont(font(Font.BOLD, 20));
        g.drawString("ParkLot", 76, 38);
        int w = g.getFontMetrics().stringWidth("ParkLot ");
        g.setFont(font(Font.PLAIN, 20));
        g.setColor(SUB);
        g.drawString("Manager", 76 + w, 38);
        g.setFont(font(Font.PLAIN, 12));
        g.drawString("연세대학교 창조관 주차장 · 관리자 대시보드", 77, 56);

        int x = 600;
        Object[][] legend = {{"빈자리", GREEN}, {"사용 중", RED}, {"선택/배정", YELLOW}};
        for (Object[] item : legend) {
            g.setColor((Color) item[1]);
            g.fillRoundRect(x, 30, 10, 10, 3, 3);
            g.setColor(SUB);
            g.drawString((String) item[0], x + 16, 40);
            x += 36 + g.getFontMetrics().stringWidth((String) item[0]);
        }

        LocalDateTime now = LocalDateTime.now();
        String[] days = {"월", "화", "수", "목", "금", "토", "일"};
        String clock = String.format("%d월 %d일 (%s)  %02d:%02d", now.getMonthValue(), now.getDayOfMonth(),
                days[now.getDayOfWeek().getValue() - 1], now.getHour(), now.getMinute());
        g.setColor(TEXT);
        g.setFont(font(Font.BOLD, 15));
        g.drawString(clock, FRAME_W - 24 - g.getFontMetrics().stringWidth(clock), 36);
        g.setColor(SUB);
        g.setFont(font(Font.PLAIN, 12));
        g.drawString("관리자 모드", FRAME_W - 24 - g.getFontMetrics().stringWidth("관리자 모드"), 54);

        for (int i = 0; i < 5; i++) { // 주차장 카드 그림자
            g.setColor(new Color(20, 30, 50, 8 + i * 3));
            g.fillRoundRect(19 + i, 86 + i, LotPanel.LOT_W + 10 - i * 2, LotPanel.LOT_H + 6 - i * 2, 26, 26);
        }
    }

    // ===== 공통 그리기 도구 (LotPanel, SidebarPanel에서도 사용) =====

    private static String pickFont() {
        Set<String> families = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String f : new String[]{"Pretendard", "Malgun Gothic", "맑은 고딕", "Apple SD Gothic Neo",
                "Noto Sans CJK KR", "NanumGothic"}) {
            if (families.contains(f)) return f;
        }
        return Font.SANS_SERIF;
    }

    static Font font(int style, float size) {
        return new Font(FONT_NAME, style, 12).deriveFont(size);
    }

    static void applyHints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        // 도트 그래픽을 확대해도 뭉개지지 않게 하는 설정
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
    }

    static Color mix(Color a, Color b, double t) {
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }

    /** 그림자가 있는 흰색 카드 배경 */
    static void drawCard(Graphics2D g, int x, int y, int w, int h) {
        for (int i = 0; i < 4; i++) {
            g.setColor(new Color(20, 30, 50, 6 + i * 3));
            g.fillRoundRect(x + i, y + i + 2, w - i * 2, h - i * 2 - 2, 20, 20);
        }
        g.setColor(Color.WHITE);
        g.fillRoundRect(x, y, w, h - 4, 18, 18);
    }

    /** 둥근 배지 */
    static void drawPill(Graphics2D g, String text, int x, int y, Color bg, Color fg, Font f) {
        g.setFont(f);
        FontMetrics fm = g.getFontMetrics();
        int w = fm.stringWidth(text) + 16, h = fm.getHeight() + 4;
        g.setColor(bg);
        g.fillRoundRect(x, y, w, h, h, h);
        g.setColor(fg);
        g.drawString(text, x + 8, y + 2 + fm.getAscent());
    }

    static String formatMinutes(long minutes) {
        return minutes >= 60 ? (minutes / 60) + "시간 " + (minutes % 60) + "분" : minutes + "분";
    }

    static String typeLabel(VehicleType type) {
        return switch (type) {
            case CAR -> "승용";
            case TRUCK -> "트럭";
            case MOTORCYCLE -> "이륜";
        };
    }
}
