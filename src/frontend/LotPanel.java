package frontend;

import api.SlotInfo;
import api.VehicleType;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

import static frontend.ParkingFrame.*;

/**
 * 주차장 맵 화면 (FR-04, FR-05, FR-06, FR-09).
 * 주차장 그리기에만 쓰이는 좌표 계산, 도트 스프라이트, 이동 애니메이션을 이 클래스 안에서 처리한다.
 * 백엔드를 직접 호출하지 않고, 받은 SlotInfo만 그리며 사용자 동작은 콜백으로 ParkingFrame에 알린다.
 */
public class LotPanel extends JPanel {
    private static final long serialVersionUID = 1L;


    // ===== 주차장 배치 (LotPanel 기준 좌표) =====
    static final int LOT_W = 860, LOT_H = 730;
    private static final int X0 = 70, SLOT_W = 76, SLOT_H = 112, COLS = 10;
    private static final int[] ROW_Y = {44, 266, 378, 600}; // A, B, C, D 구역의 위쪽 y
    private static final int LANE1 = 211, LANE2 = 545;      // A·B 사이 1차로, C·D 사이 2차로의 중앙 y
    private static final int AISLE_X = 35;                  // 1·2차로를 잇는 왼쪽 통로의 중앙 x
    private static final String ROWS = "ABCD";
    private static final int SCALE = 3;                     // 도트 1칸 = 화면 3픽셀

    // ===== 도트 스프라이트 (위에서 본 모습, 앞쪽이 위) =====
    // K 외곽선, B 차체, b 그림자, H 하이라이트, W 유리, w 유리반사, L 전조등, R 후미등, T 타이어,
    // C 화물칸, c 화물칸 그림자, P 헬멧, G/g/d 나무
    private static final String[] SEDAN = {
            "...KKKKKKKK...", "..KLBBBBBBLK..", ".KBBBHHHHBBBK.", ".KBBBBBBBBBBK.", "TKBWWWWWWWWBKT",
            "TKBWwwWWWWWBKT", "TKBWWWWWWWWBKT", ".KBBWWWWWWBBK.", ".KBBBBBBBBBBK.", ".KBHBBBBBBHBK.",
            ".KBHBBBBBBHBK.", ".KBHBBBBBBHBK.", ".KBHBBBBBBHBK.", ".KBBBBBBBBBBK.", ".KBBWWWWWWBBK.",
            "TKBWWWWWWWWBKT", "TKBWWWWWWWWBKT", "TKBBBBBBBBBBKT", ".KbBBBBBBBBbK.", ".KbbBBBBBBbbK.",
            ".KRbbbbbbbbRK.", "..KRbbbbbbRK..", "...KKKKKKKK...",
    };
    private static final String[] TRUCK = {
            "...KKKKKKKK...", "..KLBBBBBBLK..", ".KBBHHHHHHBBK.", "TKBWWWWWWWWBKT", "TKBWwwWWWWWBKT",
            "TKBBBBBBBBBBKT", ".KbbbbbbbbbbK.", ".KKKKKKKKKKKK.", ".KCCCCCCCCCCK.", "TKCCCCCCCCCCKT",
            "TKCcCCCCCCcCKT", "TKCCCCCCCCCCKT", ".KCcCCCCCCcCK.", ".KCCCCCCCCCCK.", ".KCcCCCCCCcCK.",
            ".KCCCCCCCCCCK.", ".KCcCCCCCCcCK.", ".KCCCCCCCCCCK.", ".KCcCCCCCCcCK.", ".KCCCCCCCCCCK.",
            ".KCcCCCCCCcCK.", ".KCCCCCCCCCCK.", ".KCcCCCCCCcCK.", "TKCCCCCCCCCCKT", "TKCcCCCCCCcCKT",
            "TKCCCCCCCCCCKT", ".KccccccccccK.", ".KRccccccccRK.", "..KKKKKKKKKK..",
    };
    private static final String[] MOTORCYCLE = {
            "...KK...", "..KTTK..", "..KTTK..", "...KK...", "..KBBK..", ".KBHHBK.", "KKBBBBKK", ".KPPPPK.",
            ".KPwwPK.", ".KPPPPK.", "..KBBK..", "..KBBK..", "...KK...", "..KTTK..", "..KTTK..", "...KK...",
    };
    private static final String[] TREE = {
            "....GGGG....", "..GGgGGGGG..", ".GGgGGGGGGG.", ".GgGGGGGGdG.", "GGGGGGGGGdGG", "GgGGGGGGGddG",
            "GGGGGGGGdddG", ".GGGGGGddGG.", ".GGGdGddddG.", "..GddddddG..", "....dddd....",
    };

    // ===== 상태 =====
    private List<SlotInfo> slots = new ArrayList<>();
    private final Map<String, Rectangle> slotBounds = new LinkedHashMap<>();
    private final Map<String, BufferedImage> spriteCache = new java.util.HashMap<>(); // "차종:색 번호" → 이미지
    private final BufferedImage treeSprite = makeSprite(TREE, Color.BLACK);
    private final BufferedImage asphalt = makeAsphalt();
    private String selectedSlotId;      // 노란 테두리로 강조할 공간
    private SlotInfo detailInfo;        // 말풍선에 표시 중인 차량 (없으면 null)
    private Rectangle exitButtonBounds; // 말풍선의 출차 버튼 위치

    // 애니메이션
    private final Timer animationTimer = new Timer(16, e -> stepAnimation()); // 약 60fps
    private List<Point> animationPath = new ArrayList<>();
    private double animationDistance, animationTotal;
    private VehicleType animationType;
    private String animationSlotId;
    private boolean animationEntering;
    private Runnable animationFinish;
    private double pulse; // 깜빡임 효과용 0~1

    private final Consumer<String> onVehicleClick;  // 주차된 차량 클릭 → 차량번호 전달
    private final Consumer<String> onExitRequest;   // 말풍선 출차 버튼 → 차량번호 전달

    public LotPanel(Consumer<String> onVehicleClick, Consumer<String> onExitRequest) {
        this.onVehicleClick = onVehicleClick;
        this.onExitRequest = onExitRequest;
        setOpaque(false);
        for (int row = 0; row < ROWS.length(); row++) {
            for (int col = 0; col < COLS; col++) {
                String id = ROWS.charAt(row) + "-" + String.format("%02d", col + 1);
                slotBounds.put(id, new Rectangle(X0 + col * SLOT_W, ROW_Y[row], SLOT_W, SLOT_H));
            }
        }
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) { handleClick(e.getPoint()); }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                boolean hand = (exitButtonBounds != null && exitButtonBounds.contains(e.getPoint()))
                        || occupiedInfoAt(e.getPoint()) != null;
                setCursor(Cursor.getPredefinedCursor(hand ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            }
        });
    }

    // ===== 외부(ParkingFrame)에서 호출하는 메서드 =====

    /** 백엔드에서 받은 전체 공간 상태로 다시 그린다. */
    public void updateSlots(List<SlotInfo> slots) {
        this.slots = new ArrayList<>(slots);
        repaint();
    }

    /** 공간을 노란 테두리로 강조한다 (검색 결과 표시, FR-08). */
    public void highlight(String slotId) {
        this.selectedSlotId = slotId;
        repaint();
    }

    /** 차량 상세 말풍선을 연다. null을 넘기면 말풍선을 닫는다 (FR-09). */
    public void showDetail(SlotInfo info) {
        this.detailInfo = (info != null && info.isOccupied()) ? info : null;
        this.selectedSlotId = detailInfo != null ? detailInfo.getSlotId() : null;
        repaint();
    }

    /** 말풍선에 표시 중인 차량번호 (없으면 null). 화면 갱신 시 최신 정보로 다시 열 때 사용한다. */
    public String getDetailPlate() {
        return detailInfo != null ? detailInfo.getPlate() : null;
    }

    /** 입구에서 배정된 공간까지 이동하는 애니메이션 (FR-05). 끝나면 onFinish를 호출한다. */
    public void playEnter(String slotId, VehicleType type, Runnable onFinish) {
        startAnimation(getEntryPath(slotId), slotId, type, true, onFinish);
    }

    /** 주차 공간에서 출구까지 이동하는 애니메이션 (FR-06). 끝나면 onFinish를 호출한다. */
    public void playExit(String slotId, VehicleType type, Runnable onFinish) {
        startAnimation(getExitPath(slotId), slotId, type, false, onFinish);
    }

    public boolean isAnimating() {
        return animationTimer.isRunning();
    }

    // ===== 애니메이션 =====

    private void startAnimation(List<Point> path, String slotId, VehicleType type, boolean entering, Runnable onFinish) {
        animationPath = path;
        animationSlotId = slotId;
        animationType = type;
        animationEntering = entering;
        animationFinish = onFinish;
        animationDistance = 0;
        animationTotal = 0;
        for (int i = 1; i < path.size(); i++) animationTotal += path.get(i - 1).distance(path.get(i));
        animationTimer.start();
    }

    private void stepAnimation() {
        pulse = (pulse + 0.016) % 1.0;
        animationDistance += 6;
        if (animationDistance >= animationTotal) {
            animationTimer.stop();
            animationSlotId = null;
            if (animationFinish != null) animationFinish.run();
        }
        repaint();
    }

    /** 경로 위의 현재 위치와 진행 방향. 반환값: {x, y, 각도(라디안), 현재 구간 번호} */
    private double[] currentPose() {
        double remaining = animationDistance;
        for (int i = 1; i < animationPath.size(); i++) {
            Point a = animationPath.get(i - 1), b = animationPath.get(i);
            double len = a.distance(b);
            if (remaining <= len || i == animationPath.size() - 1) {
                double t = len == 0 ? 1 : Math.min(1, remaining / len);
                double angle = Math.atan2(b.x - a.x, -(b.y - a.y)); // 화면 위쪽이 0도
                if (!animationEntering && i == 1) angle += Math.PI;  // 출차 첫 구간은 후진으로 빠져나옴
                return new double[]{a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, angle, i};
            }
            remaining -= len;
        }
        Point last = animationPath.get(animationPath.size() - 1);
        return new double[]{last.x, last.y, 0, animationPath.size() - 1};
    }

    /** 입차 경로: 입구(1차로 왼쪽) → 왼쪽 통로 → 해당 구역 차로 → 배정 공간 (명세서 5.4) */
    private List<Point> getEntryPath(String slotId) {
        Rectangle r = slotBounds.get(slotId);
        int lane = laneOf(slotId);
        List<Point> path = new ArrayList<>();
        path.add(new Point(-40, LANE1));
        path.add(new Point(AISLE_X, LANE1));
        if (lane == LANE2) path.add(new Point(AISLE_X, LANE2));
        path.add(new Point((int) r.getCenterX(), lane));
        path.add(new Point((int) r.getCenterX(), (int) r.getCenterY()));
        return path;
    }

    /** 출차 경로: 주차 공간 → 해당 구역 차로 → 왼쪽 통로 → 출구(2차로 왼쪽) (명세서 5.4) */
    private List<Point> getExitPath(String slotId) {
        Rectangle r = slotBounds.get(slotId);
        int lane = laneOf(slotId);
        List<Point> path = new ArrayList<>();
        path.add(new Point((int) r.getCenterX(), (int) r.getCenterY()));
        path.add(new Point((int) r.getCenterX(), lane));
        path.add(new Point(AISLE_X, lane));
        if (lane == LANE1) path.add(new Point(AISLE_X, LANE2));
        path.add(new Point(-40, LANE2));
        return path;
    }

    private static int laneOf(String slotId) {
        char row = slotId.charAt(0);
        return (row == 'A' || row == 'B') ? LANE1 : LANE2;
    }

    private static boolean facesUp(String slotId) {
        char row = slotId.charAt(0);
        return row == 'A' || row == 'C'; // A, C 구역은 차로 위쪽에 있어서 앞을 위로 두고 주차
    }

    // ===== 클릭 처리 =====

    private void handleClick(Point p) {
        if (detailInfo != null && exitButtonBounds != null && exitButtonBounds.contains(p)) {
            onExitRequest.accept(detailInfo.getPlate());
            return;
        }
        SlotInfo info = occupiedInfoAt(p);
        if (info != null) onVehicleClick.accept(info.getPlate());
        else showDetail(null);
    }

    private SlotInfo occupiedInfoAt(Point p) {
        String slotId = findSlotAt(p);
        if (slotId == null || slotId.equals(animationSlotId)) return null;
        for (SlotInfo s : slots) {
            if (s.getSlotId().equals(slotId) && s.isOccupied()) return s;
        }
        return null;
    }

    private String findSlotAt(Point p) {
        for (Map.Entry<String, Rectangle> e : slotBounds.entrySet()) {
            if (e.getValue().contains(p)) return e.getKey();
        }
        return null;
    }

    // ===== 그리기 =====

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        applyHints(g);
        g.setClip(new RoundRectangle2D.Double(0, 0, LOT_W, LOT_H, 22, 22));
        g.drawImage(asphalt, 0, 0, null);

        g.setFont(font(Font.BOLD, 14));
        g.setColor(new Color(255, 255, 255, 235));
        g.drawString("1F 지상 주차장", 20, 28);
        g.setFont(font(Font.PLAIN, 12));
        g.setColor(new Color(255, 255, 255, 140));
        g.drawString("총 " + slotBounds.size() + "면 · 차량을 클릭하면 상세 정보", 128, 28);

        drawPlanter(g, ROW_Y[0]);
        drawPlanter(g, ROW_Y[3]);
        g.setColor(new Color(0x9AA1AB)); // B·C 사이 중앙 분리대
        g.fillRect(X0, ROW_Y[2] - 3, SLOT_W * COLS, 6);
        drawLane(g, LANE1, true);
        drawLane(g, LANE2, false);
        g.setColor(alpha(YELLOW, 150));
        g.setStroke(new BasicStroke(3, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{14, 12}, 0));
        g.drawLine(AISLE_X, LANE1 + 30, AISLE_X, LANE2 - 30);

        for (Map.Entry<String, Rectangle> e : slotBounds.entrySet()) drawSlotLines(g, e.getKey(), e.getValue());
        drawGate(g, LANE1, "IN", GREEN, isAnimating() && animationEntering);
        drawGate(g, LANE2, "OUT", RED, isAnimating() && !animationEntering);

        for (SlotInfo s : slots) {
            if (!s.isOccupied() || s.getSlotId().equals(animationSlotId)) continue; // 출차 중인 차는 애니메이션으로 그림
            Rectangle r = slotBounds.get(s.getSlotId());
            boolean up = facesUp(s.getSlotId());
            drawVehicle(g, getSprite(s.getType(), s.getSlotId()), r.getCenterX(), r.getCenterY() + (up ? -4 : 4), up ? 0 : Math.PI);
        }
        if (isAnimating()) drawAnimation(g);

        if (selectedSlotId != null) {
            Rectangle r = slotBounds.get(selectedSlotId);
            g.setColor(YELLOW);
            g.setStroke(new BasicStroke(3));
            g.drawRoundRect(r.x + 3, r.y + 3, r.width - 6, r.height - 6, 12, 12);
        }
        exitButtonBounds = null;
        if (detailInfo != null) drawBubble(g, detailInfo);
        g.dispose();
    }

    private void drawAnimation(Graphics2D g) {
        double[] pose = currentPose();
        int segment = (int) pose[3];
        if (animationEntering) { // 남은 경로(점선)와 도착 공간(깜빡이는 테두리) 표시 (FR-05)
            Path2D path = new Path2D.Double();
            path.moveTo(pose[0], pose[1]);
            for (int i = segment; i < animationPath.size(); i++) path.lineTo(animationPath.get(i).x, animationPath.get(i).y);
            g.setColor(alpha(YELLOW, 210));
            g.setStroke(new BasicStroke(3, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10,
                    new float[]{2, 10}, (float) ((1 - pulse) * 12)));
            g.draw(path);
            Rectangle r = slotBounds.get(animationSlotId);
            int a = (int) (140 + 100 * Math.sin(pulse * 2 * Math.PI));
            g.setColor(new Color(255, 200, 61, Math.max(40, Math.min(255, a))));
            g.setStroke(new BasicStroke(3, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{8, 6}, 0));
            g.drawRoundRect(r.x + 5, r.y + 5, r.width - 10, r.height - 10, 10, 10);
            drawPill(g, "배정 " + animationSlotId, r.x + 6, facesUp(animationSlotId) ? r.y + 10 : r.y + r.height - 32,
                    YELLOW, new Color(0x3A2E00), font(Font.BOLD, 10));
        }
        drawVehicle(g, getSprite(animationType, animationSlotId), pose[0], pose[1], pose[2]);
    }

    private void drawVehicle(Graphics2D g, BufferedImage sprite, double cx, double cy, double angle) {
        int w = sprite.getWidth() * SCALE, h = sprite.getHeight() * SCALE;
        AffineTransform old = g.getTransform();
        g.translate(cx, cy);
        g.rotate(angle);
        g.setColor(new Color(0, 0, 0, 80));
        g.fillRoundRect(-w / 2 + 2, -h / 2 + 4, w, h, 12, 12);
        g.drawImage(sprite, -w / 2, -h / 2, w, h, null);
        g.setTransform(old);
    }

    private void drawSlotLines(Graphics2D g, String slotId, Rectangle r) {
        boolean up = facesUp(slotId);
        g.setColor(new Color(255, 255, 255, 215));
        g.setStroke(new BasicStroke(2.5f));
        g.drawLine(r.x, r.y, r.x, r.y + r.height);
        g.drawLine(r.x + r.width, r.y, r.x + r.width, r.y + r.height);
        char row = slotId.charAt(0);
        if (row == 'A') g.drawLine(r.x, r.y, r.x + r.width, r.y);
        if (row == 'D') g.drawLine(r.x, r.y + r.height, r.x + r.width, r.y + r.height);

        int labelY = up ? r.y + r.height - 8 : r.y + 16;
        g.setFont(font(Font.BOLD, 10));
        g.setColor(new Color(255, 255, 255, 120));
        g.drawString(slotId, r.x + 8, labelY);
        if (!isOccupied(slotId) || slotId.equals(animationSlotId)) {
            g.setColor(GREEN);
            g.fillOval(r.x + r.width - 16, labelY - 8, 8, 8);
        }
    }

    private boolean isOccupied(String slotId) {
        for (SlotInfo s : slots) if (s.getSlotId().equals(slotId)) return s.isOccupied();
        return false;
    }

    private void drawPlanter(Graphics2D g, int y) {
        int w = AISLE_X * 2 - 6;
        g.setColor(new Color(0x8C7B6B));
        g.fillRoundRect(6, y + 4, w - 6, SLOT_H - 8, 10, 10);
        g.setColor(new Color(0x3E8E4F));
        g.fillRoundRect(10, y + 8, w - 14, SLOT_H - 16, 8, 8);
        g.drawImage(treeSprite, 14, y + 12, 12 * SCALE, 11 * SCALE, null);
        g.drawImage(treeSprite, 22, y + 56, 12 * SCALE, 11 * SCALE, null);
    }

    private void drawLane(Graphics2D g, int cy, boolean rightward) {
        g.setColor(alpha(YELLOW, 170));
        g.setStroke(new BasicStroke(3, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{18, 14}, 0));
        g.drawLine(X0 + 10, cy, X0 + SLOT_W * COLS - 10, cy);
        int d = rightward ? 1 : -1;
        for (int x = X0 + 120; x < X0 + SLOT_W * COLS; x += 220) { // 진행 방향 화살표
            Path2D arrow = new Path2D.Double();
            arrow.moveTo(x - 16 * d, cy - 22); arrow.lineTo(x + 4 * d, cy - 22); arrow.lineTo(x + 4 * d, cy - 30);
            arrow.lineTo(x + 18 * d, cy - 17); arrow.lineTo(x + 4 * d, cy - 4); arrow.lineTo(x + 4 * d, cy - 12);
            arrow.lineTo(x - 16 * d, cy - 12); arrow.closePath();
            g.setColor(new Color(255, 255, 255, 70));
            g.fill(arrow);
        }
    }

    private void drawGate(Graphics2D g, int cy, String label, Color color, boolean open) {
        int top = cy - 55, bottom = cy + 55;
        g.setColor(new Color(0xD9DDE3));
        g.fillRoundRect(6, top + 4, 22, 22, 6, 6);
        g.setColor(new Color(0x5B6472));
        g.fillRect(10, top + 8, 14, 8);
        int len = open ? 18 : bottom - top - 34; // 차단봉: 열리면 짧게
        for (int i = 0; i < len; i += 8) {
            g.setColor((i / 8) % 2 == 0 ? new Color(0xEF4444) : Color.WHITE);
            g.fillRect(14, top + 26 + i, 6, Math.min(8, len - i));
        }
        drawPill(g, label, 6, bottom - 26, color, Color.WHITE, font(Font.BOLD, 11));
    }

    private void drawBubble(Graphics2D g, SlotInfo info) {
        Rectangle r = slotBounds.get(info.getSlotId());
        int bw = 240, bh = 152;
        int bx = (int) Math.max(10, Math.min(LOT_W - bw - 10, r.getCenterX() - bw / 2.0));
        boolean below = facesUp(info.getSlotId()); // A·C 구역은 아래 차로 쪽에, B·D 구역은 위 차로 쪽에 표시
        int by = below ? r.y + r.height + 10 : r.y - bh - 10;

        for (int i = 0; i < 6; i++) {
            g.setColor(new Color(0, 0, 0, 14));
            g.fillRoundRect(bx - i, by - i + 6, bw + i * 2, bh + i * 2, 18 + i, 18 + i);
        }
        g.setColor(Color.WHITE);
        g.fillRoundRect(bx, by, bw, bh, 16, 16);
        Path2D tip = new Path2D.Double();
        double tx = r.getCenterX();
        if (below) { tip.moveTo(tx - 9, by + 1); tip.lineTo(tx, by - 9); tip.lineTo(tx + 9, by + 1); }
        else { tip.moveTo(tx - 9, by + bh - 1); tip.lineTo(tx, by + bh + 9); tip.lineTo(tx + 9, by + bh - 1); }
        g.fill(tip);

        g.setColor(TEXT);
        g.setFont(font(Font.BOLD, 19));
        g.drawString(info.getPlate(), bx + 16, by + 34);
        String chip = info.getSlotId() + " · " + typeLabel(info.getType());
        g.setFont(font(Font.BOLD, 11));
        int chipW = g.getFontMetrics().stringWidth(chip) + 16;
        drawPill(g, chip, bx + bw - chipW - 14, by + 16, new Color(0xEEF2FF), PRIMARY, font(Font.BOLD, 11));

        g.setFont(font(Font.PLAIN, 12));
        g.setColor(SUB);
        g.drawString(String.format("입차 %02d:%02d  ·  경과 %s", info.getEntryTime().getHour(),
                info.getEntryTime().getMinute(), formatMinutes(info.getElapsedMinutes())), bx + 16, by + 56);
        g.setColor(LINE);
        g.fillRect(bx + 16, by + 68, bw - 32, 1);
        g.setColor(SUB);
        g.drawString("예상 요금", bx + 16, by + 92);
        g.setFont(font(Font.BOLD, 20));
        g.setColor(PRIMARY);
        String fee = String.format("₩%,d", info.getEstimatedFee());
        g.drawString(fee, bx + bw - 16 - g.getFontMetrics().stringWidth(fee), by + 94);

        exitButtonBounds = new Rectangle(bx + 16, by + 106, bw - 32, 34);
        boolean enabled = !isAnimating();
        g.setColor(enabled ? new Color(0xFFEBEE) : new Color(0xF2F2F2));
        g.fillRoundRect(exitButtonBounds.x, exitButtonBounds.y, exitButtonBounds.width, exitButtonBounds.height, 10, 10);
        g.setColor(enabled ? new Color(0xE53935) : SUB);
        g.setFont(font(Font.BOLD, 13));
        String label = "출차 처리";
        g.drawString(label, exitButtonBounds.x + (exitButtonBounds.width - g.getFontMetrics().stringWidth(label)) / 2,
                exitButtonBounds.y + 22);
    }

    // ===== 스프라이트와 배경 이미지 =====

    private static final Color[] CAR_COLORS = {new Color(0x3E7BFA), new Color(0xE5484D), new Color(0xE9ECEF),
            new Color(0xF5C542), new Color(0x353A44), new Color(0xA9B1BC), new Color(0x7C5CFF)};
    private static final Color[] TRUCK_COLORS = {new Color(0xF08C2E), new Color(0x3E7BFA)};
    private static final Color[] MOTORCYCLE_COLORS = {new Color(0xE5484D), new Color(0x7C5CFF)};

    /**
     * 차종별 도트 스프라이트. 색은 공간 ID로 정해서, 입차 애니메이션과 주차 후 화면에서 같은 차가 같은 색으로 보이게 한다.
     * 한 번 만든 이미지는 캐시에 보관한다.
     */
    private BufferedImage getSprite(VehicleType type, String slotId) {
        Color[] palette = switch (type) {
            case CAR -> CAR_COLORS;
            case TRUCK -> TRUCK_COLORS;
            case MOTORCYCLE -> MOTORCYCLE_COLORS;
        };
        int colorIndex = slotId == null ? 0 : Math.floorMod(slotId.hashCode() * 31 + 7, palette.length);
        String[] art = switch (type) {
            case CAR -> SEDAN;
            case TRUCK -> TRUCK;
            case MOTORCYCLE -> MOTORCYCLE;
        };
        return spriteCache.computeIfAbsent(type + ":" + colorIndex, k -> makeSprite(art, palette[colorIndex]));
    }

    /** 차종 선택 버튼 아이콘용 (SidebarPanel에서 사용) */
    static BufferedImage iconFor(VehicleType type) {
        return switch (type) {
            case CAR -> makeSprite(SEDAN, CAR_COLORS[0]);
            case TRUCK -> makeSprite(TRUCK, TRUCK_COLORS[0]);
            case MOTORCYCLE -> makeSprite(MOTORCYCLE, MOTORCYCLE_COLORS[0]);
        };
    }

    private static BufferedImage makeSprite(String[] rows, Color body) {
        int w = rows[0].length(), h = rows.length;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                Color c = switch (rows[y].charAt(x)) {
                    case 'K' -> new Color(0x1A1D23);
                    case 'B' -> body;
                    case 'b' -> mix(body, Color.BLACK, 0.28);
                    case 'H' -> mix(body, Color.WHITE, 0.45);
                    case 'W' -> new Color(0x2E3A4D);
                    case 'w' -> new Color(0x8FB3D9);
                    case 'L' -> new Color(0xFFF3B0);
                    case 'R' -> new Color(0xFF4D4D);
                    case 'T' -> new Color(0x0E0F12);
                    case 'C' -> new Color(0xE6E9EE);
                    case 'c' -> new Color(0xC3C9D2);
                    case 'P' -> new Color(0xF4F4F4);
                    case 'G' -> new Color(0x3FA34D);
                    case 'g' -> new Color(0x7ED07F);
                    case 'd' -> new Color(0x2C7A3A);
                    default -> null;
                };
                if (c != null) img.setRGB(x, y, c.getRGB());
            }
        }
        return img;
    }

    private static BufferedImage makeAsphalt() {
        BufferedImage img = new BufferedImage(LOT_W, LOT_H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0x3B4049));
        g.fillRect(0, 0, LOT_W, LOT_H);
        Random random = new Random(3);
        for (int i = 0; i < 9000; i++) { // 2x2 도트 노이즈로 아스팔트 질감
            g.setColor(random.nextBoolean() ? new Color(0x434954) : new Color(0x353941));
            g.fillRect(random.nextInt(LOT_W / 2) * 2, random.nextInt(LOT_H / 2) * 2, 2, 2);
        }
        g.dispose();
        return img;
    }
}
