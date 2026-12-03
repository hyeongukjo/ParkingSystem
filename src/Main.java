import api.ParkingService;
import frontend.MockParkingService;
import frontend.ParkingFrame;

import javax.swing.SwingUtilities;
import java.time.Clock;

/**
 * 프로그램 시작점. ParkingService 구현체를 만들어 화면(ParkingFrame)에 주입한다.
 * 백엔드 완성 전에는 MockParkingService를 쓰고, 완성 후에는 아래 한 줄만 바꾸면 된다.
 *   ParkingService service = new backend.ParkingServiceImpl(Clock.systemDefaultZone());
 */
public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ParkingService service = new MockParkingService(Clock.systemDefaultZone());
            new ParkingFrame(service).setVisible(true);
        });
    }
}
