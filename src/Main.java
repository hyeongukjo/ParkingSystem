import api.ParkingService;
import backend.ParkingServiceImpl;
import frontend.ParkingFrame;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.time.Clock;

/**
 * 프로그램 시작점.
 * 실제 백엔드 구현체를 생성하여 ParkingFrame에 주입하고,
 * 프로그램 시작 시 저장 파일 오류를 안내한다.
 */
public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Clock clock = Clock.systemDefaultZone();
            ParkingServiceImpl service = new ParkingServiceImpl(clock);

            ParkingFrame frame = new ParkingFrame(service);
            frame.setVisible(true);

            // 시작 시 저장 파일을 읽지 못했으면 안내한다 (명세서 8.1, 이 경우 입·출차가 제한됨)
            String storageError = service.getStorageError();
            if (storageError != null) {
                JOptionPane.showMessageDialog(frame,
                        storageError + "\n저장 파일을 확인하기 전까지 입·출차가 제한됩니다.",
                        "저장 파일 오류", JOptionPane.WARNING_MESSAGE);
            }
        });
    }
}
